package com.wally.coffee.gametest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.guide.GuideBook;
import com.wally.coffee.guide.GuideStacks;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModSpecies;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.properties.Property;

import static com.wally.coffee.gametest.GameTestSupport.*;

// The guide book: crafted early, used on a server, and true to the game in what it shows. AdvancementGameTests checks
// its recipe book unlock, and src/test its text and layout.
final class GuideGameTests {
    private GuideGameTests() {}

    static void addTests() {
        test("guide_book_is_crafted_from_paper_and_a_seed", GuideGameTests::craftedFromPaperAndASeed);
        test("guide_book_is_used_on_a_server", GuideGameTests::usedOnAServer);
        test("guide_book_shows_real_things", GuideGameTests::showsRealThings);
        test("guide_book_shows_real_recipes", GuideGameTests::showsRealRecipes);
    }

    private static void craftedFromPaperAndASeed(GameTestHelper helper) {
        var level = helper.getLevel();
        for (Item seed : new Item[] {Items.WHEAT_SEEDS, ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get()}) {
            CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.PAPER), new ItemStack(seed)));
            ItemStack made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(made.is(ModItems.GUIDE_BOOK.get()), "paper and " + seed + " make the guide");
        }
        helper.succeed();
    }

    // The screen is the client's; a server only counts the use, and never loads the screen (this run is a server's)
    private static void usedOnAServer(GameTestHelper helper) {
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack book = new ItemStack(ModItems.GUIDE_BOOK.get());
        hold(player, book);
        helper.assertValueEqual(book.getHoverName().getString(), "Coffee Guide", "the book's name");
        InteractionResultHolder<ItemStack> result = book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.getResult().consumesAction(), "using the guide succeeds");
        helper.assertValueEqual(player.getStats().getValue(Stats.ITEM_USED.get(ModItems.GUIDE_BOOK.get())), 1, "times used");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    // Every picture names something the game has, and every page's text is there to show
    private static void showsRealThings(GameTestHelper helper) {
        Language language = Language.getInstance();
        List<GuideBook.Thing> things = new ArrayList<>(List.of(GuideBook.ICON));
        for (GuideBook.Page page : GuideBook.PAGES) {
            things.add(page.icon());
            for (GuideBook.Picture picture : page.pictures()) {
                if (picture instanceof GuideBook.Row row) {
                    things.addAll(row.things());
                }
            }
            for (int point = 1; point <= page.points(); point++) {
                helper.assertTrue(language.has(page.pointKey(point)), page.pointKey(point));
            }
        }
        for (GuideBook.Thing thing : things) {
            switch (thing) {
                case GuideBook.Item item -> helper.assertTrue(!GuideStacks.of(item).isEmpty(), "an item called " + item.id());
                case GuideBook.Effect effect -> helper.assertTrue(
                        BuiltInRegistries.MOB_EFFECT.containsKey(ResourceLocation.withDefaultNamespace(effect.id())), "an effect called " + effect.id());
                case GuideBook.Shrub shrub -> {
                    var plant = ModSpecies.all().stream().map(entry -> entry.plant().get())
                            .filter(block -> BuiltInRegistries.BLOCK.getKey(block).getPath().equals(shrub.species() + "_plant")).findFirst();
                    helper.assertTrue(plant.isPresent() && plant.get() instanceof CoffeePlantBlock, "a shrub of " + shrub.species());
                    helper.assertTrue(has(plant.get().getStateDefinition().getProperty("stage"), shrub.stage()), "a stage " + shrub.stage());
                    helper.assertTrue(has(plant.get().getStateDefinition().getProperty("condition"), shrub.condition()), shrub.condition());
                }
                case GuideBook.Art art -> {}
            }
        }
        helper.succeed();
    }

    private static boolean has(Property<?> property, String value) {
        return property != null && property.getValue(value).isPresent();
    }

    // Every grid the book draws is crafted by the game into what the book says, and every recipe of the mod that a
    // player needs is drawn
    private static void showsRealRecipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager().getRecipes();
        Set<String> shown = new LinkedHashSet<>();
        for (GuideBook.Page page : GuideBook.PAGES) {
            for (GuideBook.Picture picture : page.pictures()) {
                if (!(picture instanceof GuideBook.Craft craft)) {
                    continue;
                }
                // A tag's slot takes any of its items; the first and last stand for them
                for (boolean last : new boolean[] {false, true}) {
                    List<ItemStack> grid = craft.slots().stream().map(slot -> ingredient(slot, last)).toList();
                    CraftingInput input = CraftingInput.of(craft.width(), grid.size() / craft.width(), grid);
                    ItemStack wanted = GuideStacks.of(GuideBook.item(craft.result())).getFirst();
                    // Any recipe matching the grid will do: the coffee cup shares vanilla's flower pot grid
                    boolean made = false;
                    for (RecipeHolder<?> holder : recipes) {
                        if (holder.value() instanceof CraftingRecipe recipe && recipe.matches(input, level)) {
                            ItemStack result = recipe.assemble(input, level.registryAccess());
                            if (result.is(wanted.getItem()) && result.getCount() == craft.count()) {
                                made = true;
                                shown.add(holder.id().toString());
                            }
                        }
                    }
                    helper.assertTrue(made, page.id() + "'s grid makes " + craft.count() + " " + craft.result());
                }
            }
        }
        // The reader already has the guide, and the robusta beans recipe is the arabica one over again
        Set<String> skipped = Set.of(CoffeeBarista.MODID + ":guide_book", CoffeeBarista.MODID + ":robusta_beans_from_cherries");
        List<String> missing = recipes.stream().filter(holder -> holder.value() instanceof CraftingRecipe)
                .map(holder -> holder.id())
                .filter(id -> id.getNamespace().equals(CoffeeBarista.MODID)).map(ResourceLocation::toString)
                .filter(id -> !skipped.contains(id) && !shown.contains(id)).toList();
        helper.assertTrue(missing.isEmpty(), "recipes the guide does not show: " + missing);
        helper.succeed();
    }

    private static ItemStack ingredient(String slot, boolean last) {
        if (slot.isEmpty()) {
            return ItemStack.EMPTY;
        }
        GuideBook.Item item = GuideBook.item(slot);
        // Hulling needs a lot that is dry enough, so dried cherries carry a batch
        if (slot.equals("coffeebarista:dried_cherries")) {
            ItemStack dried = new ItemStack(ModItems.DRIED_CHERRIES.get());
            dried.set(ModDataComponents.BATCH.get(), GREEN);
            return dried;
        }
        List<ItemStack> stacks = GuideStacks.of(item);
        return (last ? stacks.getLast() : stacks.getFirst()).copy();
    }
}
