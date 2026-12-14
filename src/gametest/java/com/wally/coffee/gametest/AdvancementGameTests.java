package com.wally.coffee.gametest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.grind.HandGrinderBlockEntity;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.roast.RoastingPanBlock;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTriggers;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;

// The tutorial advancements and the recipe book
final class AdvancementGameTests {
    private AdvancementGameTests() {}

    static void addTests() {
        test("tutorial_advancements_load", AdvancementGameTests::tutorialAdvancementsLoad);
        test("stations_award_tutorial_advancements", AdvancementGameTests::stationsAwardTutorialAdvancements);
        test("recipe_book_unlocks_every_recipe", AdvancementGameTests::recipeBookUnlocksEveryRecipe);
    }

    // The tutorial, in order: each advancement follows the one before it
    static final List<String> TUTORIAL = List.of("root", "wild_beans", "planting", "harvest", "drying", "hulling",
            "roasting", "grinding", "brewing", "drinking");

    static AdvancementHolder advancement(GameTestHelper helper, String name) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(id(name));
        helper.assertTrue(holder != null, "advancement " + name + " loaded");
        return holder;
    }

    static boolean earned(GameTestHelper helper, ServerPlayer player, String name) {
        return player.getAdvancements().getOrStartProgress(advancement(helper, name)).isDone();
    }

    // The item a player holds at each step, which unlocks the recipe for the next one in the recipe book
    static Map<String, Item> recipeUnlockedBy() {
        return Map.of(
                "guide_book", Items.PAPER,
                "drying_rack", ModItems.ARABICA_CHERRIES.get(),
                "roasting_pan", ModItems.GREEN_COFFEE.get(),
                "hand_grinder", ModItems.ROASTED_COFFEE.get(),
                "pour_over_brewer", ModItems.GROUND_COFFEE.get(),
                "coffee_cup", ModItems.GROUND_COFFEE.get(),
                "coffee_loupe", ModItems.ROBUSTA_BEANS.get(),
                "arabica_beans_from_cherries", ModItems.ARABICA_CHERRIES.get(),
                "robusta_beans_from_cherries", ModItems.ROBUSTA_CHERRIES.get());
    }

    // Every recipe a recipe book can show has an unlock advancement that a player's item earns; hulling is a custom
    // (special) recipe, which vanilla never puts in a recipe book
    private static void recipeBookUnlocksEveryRecipe(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Map<String, Item> unlockedBy = recipeUnlockedBy();
        var recipes = server.getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.id().identifier().getNamespace().equals(CoffeeBarista.MODID)).toList();
        helper.assertValueEqual(recipes.size(), unlockedBy.size() + 1, "mod recipes");
        for (var holder : recipes) {
            String name = holder.id().identifier().getPath();
            if (holder.value().isSpecial()) {
                helper.assertValueEqual(name, "hulling", "the only special recipe");
                continue;
            }
            var unlocks = server.getAdvancements().getAllAdvancements().stream()
                    .filter(advancement -> advancement.value().rewards().recipes().contains(holder.id())).toList();
            helper.assertValueEqual(unlocks.size(), 1, name + "'s unlock advancements");
            helper.assertTrue(unlocks.getFirst().value().display().isEmpty(), name + "'s unlock is hidden");
            helper.assertTrue(holder.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe crafting
                    && crafting.category() == (name.equals("coffee_loupe") ? net.minecraft.world.item.crafting.CraftingBookCategory.EQUIPMENT
                            : net.minecraft.world.item.crafting.CraftingBookCategory.MISC), name + "'s recipe book tab");
            // A new player for each recipe, as one item can unlock several
            @SuppressWarnings("removal")
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            helper.assertTrue(!player.getRecipeBook().contains(holder.id()), name + " starts locked");
            Item item = unlockedBy.get(name);
            helper.assertTrue(item != null, name + " has an unlocking item");
            ItemStack stack = new ItemStack(item);
            player.getInventory().add(stack.copy());
            net.minecraft.advancements.triggers.CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
            helper.assertTrue(player.getRecipeBook().contains(holder.id()), item + " unlocks " + name);
        }
        helper.succeed();
    }

    private static void tutorialAdvancementsLoad(GameTestHelper helper) {
        Language language = Language.getInstance();
        Optional<Identifier> parent = Optional.empty();
        for (String name : TUTORIAL) {
            Advancement advancement = advancement(helper, name).value();
            helper.assertValueEqual(advancement.parent(), parent, name + "'s parent");
            DisplayInfo display = advancement.display().orElseThrow();
            helper.assertTrue(allTranslated(display.title(), language), name + "'s title is translated");
            helper.assertTrue(allTranslated(display.description(), language), name + "'s description is translated");
            parent = Optional.of(id(name));
        }
        helper.assertTrue(advancement(helper, "hulling").value().display().orElseThrow().description().getString().contains("16% moisture"),
                "a percent sign in a description is escaped");
        for (String station : List.of("drying", "roasting", "grinding", "brewing")) {
            helper.assertTrue(advancement(helper, station).value().criteria().values().stream()
                    .allMatch(criterion -> criterion.trigger() == ModTriggers.PROCESSED_COFFEE.get()), station + " is earned at the station");
        }
        helper.succeed();
    }

    // Working each station earns its step, and only once it has made the next product
    private static void stationsAwardTutorialAdvancements(GameTestHelper helper) {
        // A player with a connection, as the stations send it status lines; it plays in creative, so held stacks stay put
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();

        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(2));
        dryUntilReady(helper, rack);
        helper.assertTrue(!earned(helper, player, "drying"), "not dried before taking the cherries off");
        helper.useBlock(PLANT, player);
        helper.assertTrue(earned(helper, player, "drying"), "taking dried cherries off the rack earns drying");

        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        pan.add(green(2));
        helper.useBlock(PLANT, player);
        helper.assertTrue(!earned(helper, player, "roasting"), "green coffee taken off unroasted earns nothing");
        pan.add(green(2));
        roastUntil(helper, pan, RoastingPanBlock.Contents.DEVELOPING);
        helper.useBlock(PLANT, player);
        helper.assertTrue(earned(helper, player, "roasting"), "taking roasted coffee off the pan earns roasting");

        HandGrinderBlockEntity grinder = grinder(helper);
        hold(player, roasted(16));
        helper.useBlock(PLANT, player);
        hold(player, ItemStack.EMPTY);
        for (int i = 1; i < grinder.turnsNeeded(); i++) {
            helper.useBlock(PLANT, player);
        }
        helper.assertTrue(!earned(helper, player, "grinding"), "not ground before the last turn");
        helper.useBlock(PLANT, player);
        helper.assertTrue(earned(helper, player, "grinding"), "the grinder's last turn earns grinding");

        PourOverBrewerBlockEntity brewer = brewer(helper);
        hold(player, new ItemStack(Items.PAPER));
        helper.useBlock(PLANT, player);
        hold(player, groundCoffee(1));
        helper.useBlock(PLANT, player);
        hold(player, waterBottle());
        helper.useBlock(PLANT, player);
        drainThrough(helper, brewer);
        helper.assertTrue(!earned(helper, player, "brewing"), "not brewed before a cup is filled");
        hold(player, new ItemStack(ModItems.COFFEE_CUP.get()));
        helper.useBlock(PLANT, player);
        helper.assertTrue(earned(helper, player, "brewing"), "filling a cup earns brewing");

        helper.assertTrue(!earned(helper, player, "drinking"), "not drunk yet");
        ItemStack coffee = player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(ModItems.BREWED_COFFEE.get()))
                .findFirst().orElseThrow();
        drinkOne(player, coffee);
        helper.assertTrue(earned(helper, player, "drinking"), "drinking the cup earns drinking");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }
}
