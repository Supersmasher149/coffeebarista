package com.wally.coffee.gametest;

import java.util.List;
import io.netty.buffer.Unpooled;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTags;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// The carafe brewer and the coffee cup
final class BrewGameTests {
    private BrewGameTests() {}

    static void addTests() {
        test("brewer_brews_an_ordinary_cup", BrewGameTests::brewerBrewsAnOrdinaryCup);
        test("brewer_takes_each_step_in_order", BrewGameTests::brewerTakesEachStepInOrder);
        test("brewer_refuses_grounds_without_a_filter", BrewGameTests::brewerRefusesGroundsWithoutAFilter);
        test("brewer_brews_with_a_filter_loaded_first", BrewGameTests::brewerBrewsWithAFilterLoadedFirst);
        test("empty_hand_takes_back_a_dry_filter_and_grounds", BrewGameTests::emptyHandTakesBackADryFilterAndGrounds);
        test("wet_filter_is_used_up_with_the_last_cup", BrewGameTests::wetFilterIsUsedUpWithTheLastCup);
        test("brewer_saved_before_filters_still_loads", BrewGameTests::brewerSavedBeforeFiltersStillLoads);
        test("brewer_ticks_on_its_own", BrewGameTests::brewerTicks);
        test("brewer_survives_saving", BrewGameTests::brewerSurvivesSaving);
        test("breaking_brewer_drops_dry_grounds", BrewGameTests::breakingBrewerDropsDryGrounds);
        test("brewed_batch_survives_saving", BrewGameTests::brewedBatchSurvivesSaving);
        test("brewed_tooltip_is_translated", BrewGameTests::brewedTooltipIsTranslated);
        test("brewer_and_cup_recipes_load", BrewGameTests::brewerAndCupRecipesLoad);
    }

    static PourOverBrewerBlockEntity brewer(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(PLANT, ModBlocks.POUR_OVER_BREWER.get());
        return GameTestSupport.blockEntity(helper, PLANT, PourOverBrewerBlockEntity.class);
    }

    // A brewer with a paper filter already in its cone
    static PourOverBrewerBlockEntity filteredBrewer(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        helper.assertTrue(brewer.addFilter(new ItemStack(Items.PAPER)), "a paper filter goes in");
        return brewer;
    }

    static PourOverBrewerBlock.Stage brewerShows(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(PourOverBrewerBlock.STAGE);
    }

    static void drainThrough(GameTestHelper helper, PourOverBrewerBlockEntity brewer) {
        for (int i = 0; i < 10 * 60 * 20 && brewer.cups() == 0; i++) {
            brewer.brew(1);
        }
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.READY, "brewer shows a full carafe");
    }

    private static void brewerBrewsAnOrdinaryCup(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        hold(player, new ItemStack(Items.PAPER, 2));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "one paper used");
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.FILTER, "a filter in the cone");
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "a second filter doesn't fit");
        hold(player, groundCoffee(5));
        helper.useBlock(PLANT, player);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewer.grounds().getCount(), 2, "two grounds in the filter");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "an empty hand takes the dry filter and grounds back");

        hold(player, new ItemStack(Items.PAPER));
        helper.useBlock(PLANT, player);
        hold(player, groundCoffee(1));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.GROUNDS, "grounds in the filter");
        hold(player, waterBottle());
        helper.useBlock(PLANT, player);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "the bottle comes back empty");
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.BREWING, "dripping through");

        hold(player, new ItemStack(ModItems.COFFEE_CUP.get(), 3));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "no coffee before it has drained");
        drainThrough(helper, brewer);
        int expected = PourOver.ticks(PourOver.drawdown(GROUND_BATCH, 1, 1));
        helper.assertValueEqual((int) Math.round(brewer.seconds() / PourOver.SECONDS_PER_TICK), expected, "drained on time");
        helper.assertValueEqual(brewer.cups(), 1, "one cup");

        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "one cup filled");
        ItemStack coffee = player.getInventory().items.stream().filter(s -> s.is(ModItems.BREWED_COFFEE.get()))
                .findFirst().orElseThrow();
        CoffeeBatch batch = coffee.get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(batch, PourOver.brew(GROUND_BATCH, 1, 1), "the cup carries the brew");
        helper.assertValueEqual(batch.brew().orElseThrow().ratio(), 250.0 / 15, "ordinary ratio");
        helper.assertValueEqual(batch.grind(), GROUND_BATCH.grind(), "and the grind");
        helper.assertTrue(batch.extraction().isPresent(), "and its extraction");
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "the last cup empties the brewer");
        helper.succeed();
    }

    // Ground coffee needs a filter in the cone first, and says so
    private static void brewerRefusesGroundsWithoutAFilter(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(Items.PAPER.getDefaultInstance().is(ModTags.BREW_FILTERS), "paper is a brew filter");
        helper.assertTrue(!new ItemStack(Items.STICK).is(ModTags.BREW_FILTERS), "a stick is not");
        hold(player, groundCoffee(2));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "the grounds stay in hand");
        helper.assertValueEqual(brewer.grounds().getCount(), 0, "nothing in the brewer");
        helper.assertValueEqual(brewer.addGrounds(groundCoffee(1)), 0, "not through the block entity either");
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "still an empty carafe");
        helper.assertValueEqual(Component.translatable("coffeebarista.brew.no_filter").getString(), "No filter in the brewer. Use Paper on it first.",
                "the message says what to do");
        hold(player, waterBottle());
        helper.useBlock(PLANT, player);
        helper.assertTrue(player.getMainHandItem().is(Items.POTION), "no water into an empty carafe");

        hold(player, new ItemStack(Items.STICK));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "other items are no filter");
        helper.succeed();
    }

    // Filter, then grounds, then water, brews the same cup it always did
    private static void brewerBrewsWithAFilterLoadedFirst(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        hold(player, new ItemStack(Items.PAPER));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.FILTER, "filter only");
        hold(player, groundCoffee(2));
        helper.useBlock(PLANT, player);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.GROUNDS, "dry grounds in the filter");
        hold(player, waterBottle());
        helper.useBlock(PLANT, player);
        hold(player, waterBottle());
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.BREWING, "dripping");
        helper.assertValueEqual(helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(PourOverBrewerBlock.LEVEL), 0, "the carafe starts empty");
        brewer.brew(PourOver.ticks(brewer.drawdown()) / 2);
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(PourOverBrewerBlock.LEVEL) > 0, "the level rises halfway");
        drainThrough(helper, brewer);
        helper.assertValueEqual(helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(PourOverBrewerBlock.LEVEL),
                PourOverBrewerBlock.LEVEL_FULL, "a full carafe");
        helper.assertValueEqual(brewer.cups(), PourOver.cups(2, 2), "the same cups as ever");
        hold(player, new ItemStack(ModItems.COFFEE_CUP.get()));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().get(ModDataComponents.BATCH.get()), PourOver.brew(GROUND_BATCH, 2, 2), "the same brew as ever");
        helper.succeed();
    }

    // An empty hand takes a dry filter back along with the grounds in it, but not once the water is on
    private static void emptyHandTakesBackADryFilterAndGrounds(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        hold(player, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "the bare filter comes out");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(Items.PAPER)), "and drops as the paper it was");
        helper.assertTrue(!brewer.hasFilter(), "no filter left");

        brewer.addFilter(new ItemStack(Items.PAPER));
        brewer.addGrounds(groundCoffee(3));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "filter and grounds both come out");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> ItemStack.matches(s, groundCoffee(3))), "the grounds dropped");
        helper.assertTrue(drops(helper).stream().filter(s -> s.is(Items.PAPER)).mapToInt(ItemStack::getCount).sum() == 2, "and the second filter");
        helper.assertValueEqual(brewer.grounds().getCount(), 0, "none left in the brewer");

        brewer.addFilter(new ItemStack(Items.PAPER));
        brewer.addGrounds(groundCoffee(1));
        brewer.pour(1);
        hold(player, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.BREWING, "a wet filter stays");
        helper.assertTrue(brewer.hasFilter(), "still in the cone");
        helper.succeed();
    }

    // A wet filter goes with the spent grounds when the last cup is poured, and with the brewer when it breaks
    private static void wetFilterIsUsedUpWithTheLastCup(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        brewer.addGrounds(groundCoffee(2));
        brewer.pour(2);
        drainThrough(helper, brewer);
        int cups = brewer.cups();
        for (int i = 1; i < cups; i++) {
            brewer.serve();
            helper.assertTrue(brewer.hasFilter(), "the filter stays while cups remain");
        }
        helper.assertTrue(brewer.serve().isPresent(), "the last cup");
        helper.assertTrue(!brewer.hasFilter(), "the wet filter is used up");
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "an empty carafe, needing a new filter");
        helper.assertValueEqual(brewer.addGrounds(groundCoffee(1)), 0, "so the next grounds are refused");

        PourOverBrewerBlockEntity wet = filteredBrewer(helper);
        wet.addGrounds(groundCoffee(1));
        wet.pour(1);
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        helper.assertTrue(drops(helper).stream().noneMatch(s -> s.is(Items.PAPER) || s.is(ModItems.GROUND_COFFEE.get())), "a wet brewer loses its brew");
        helper.succeed();
    }

    // Brewers saved before filters existed carry on: grounds, or a brew under way, count as having a filter
    private static void brewerSavedBeforeFiltersStillLoads(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        brewer.addFilter(new ItemStack(Items.PAPER));
        brewer.addGrounds(groundCoffee(2));
        brewer.pour(2);
        brewer.brew(30);
        var registries = helper.getLevel().registryAccess();
        net.minecraft.nbt.CompoundTag old = brewer.saveWithFullMetadata(registries);
        helper.assertTrue(old.getBoolean("filter"), "a filter is saved");
        old.remove("filter");
        old.remove("filter_item");
        PourOverBrewerBlockEntity copy = (PourOverBrewerBlockEntity) BlockEntity.loadStatic(brewer.getBlockPos(), brewer.getBlockState(), old, registries);
        helper.assertTrue(copy.hasFilter(), "a brew under way keeps a filter");
        helper.assertValueEqual(copy.stage(), PourOverBrewerBlock.Stage.BREWING, "still brewing");
        helper.assertValueEqual(copy.seconds(), brewer.seconds(), "with its progress");
        helper.assertValueEqual(copy.pours(), 2, "and its water");

        PourOverBrewerBlockEntity dry = new PourOverBrewerBlockEntity(brewer.getBlockPos(), brewer.getBlockState());
        dry.addFilter(new ItemStack(Items.PAPER));
        dry.addGrounds(groundCoffee(1));
        net.minecraft.nbt.CompoundTag dryOld = dry.saveWithFullMetadata(registries);
        dryOld.remove("filter");
        dryOld.remove("filter_item");
        PourOverBrewerBlockEntity dryCopy = (PourOverBrewerBlockEntity) BlockEntity.loadStatic(dry.getBlockPos(), dry.getBlockState(), dryOld, registries);
        helper.assertValueEqual(dryCopy.stage(), PourOverBrewerBlock.Stage.GROUNDS, "dry grounds keep a filter");
        helper.assertValueEqual(dryCopy.addGrounds(groundCoffee(1)), 1, "and take another dose");

        PourOverBrewerBlockEntity bare = new PourOverBrewerBlockEntity(brewer.getBlockPos(), brewer.getBlockState());
        net.minecraft.nbt.CompoundTag bareOld = bare.saveWithFullMetadata(registries);
        helper.assertValueEqual(((PourOverBrewerBlockEntity) BlockEntity.loadStatic(bare.getBlockPos(), bare.getBlockState(), bareOld, registries)).stage(),
                PourOverBrewerBlock.Stage.EMPTY, "an empty brewer stays empty");
        helper.succeed();
    }

    private static void brewerTakesEachStepInOrder(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        hold(player, waterBottle());
        helper.useBlock(PLANT, player);
        helper.assertTrue(player.getMainHandItem().is(Items.POTION), "no water without grounds");
        helper.assertValueEqual(brewer.addGrounds(roasted(1)), 0, "whole beans don't go in the filter");
        ItemStack cup = new ItemStack(ModItems.BREWED_COFFEE.get());
        cup.set(ModDataComponents.BATCH.get(), PourOver.brew(GROUND_BATCH, 1, 1));
        helper.assertValueEqual(brewer.addGrounds(cup), 0, "coffee can't be brewed twice");
        helper.assertValueEqual(brewer.addGrounds(groundCoffee(6)), PourOver.MAX_GROUNDS, "the filter takes four");

        hold(player, new ItemStack(Items.WATER_BUCKET));
        helper.useBlock(PLANT, player);
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket comes back empty");
        helper.assertValueEqual(brewer.pours(), PourOverBrewerBlock.POURS_PER_BUCKET, "a bucket is three pours");
        helper.assertValueEqual(brewer.addGrounds(groundCoffee(1)), 0, "no more grounds once the water is on");
        hold(player, new ItemStack(Items.WATER_BUCKET));
        helper.useBlock(PLANT, player);
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "no room for another bucket");
        helper.assertTrue(brewer.pour(1), "a last bottle fits");
        helper.assertTrue(!brewer.pour(1), "but no more");

        hold(player, new ItemStack(Items.STICK));
        helper.useBlock(PLANT, player);
        hold(player, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        helper.useBlock(PLANT, player);
        hold(player, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(brewer.grounds().getCount(), PourOver.MAX_GROUNDS, "nothing else empties a brewing filter");
        helper.assertTrue(drops(helper).isEmpty(), "wet grounds don't come back out");

        drainThrough(helper, brewer);
        helper.assertValueEqual(brewer.cups(), PourOver.cups(4, 4), "a full brew fills several cups");
        helper.assertTrue(!brewer.pour(1), "no water onto a full carafe");
        for (int i = 0; i < PourOver.cups(4, 4); i++) {
            helper.assertTrue(brewer.serve().isPresent(), "cup " + (i + 1));
        }
        helper.assertTrue(brewer.serve().isEmpty(), "the carafe is empty");
        helper.assertValueEqual(brewer.stage(), PourOverBrewerBlock.Stage.EMPTY, "ready for the next brew");
        helper.succeed();
    }

    private static void brewerTicks(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        brewer.addGrounds(groundCoffee(1));
        brewer.pour(1);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(brewer.seconds() >= 35 * PourOver.SECONDS_PER_TICK, "one step a tick, ran " + brewer.seconds() + "s");
            helper.succeed();
        });
    }

    private static void brewerSurvivesSaving(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        brewer.addGrounds(groundCoffee(2));
        brewer.pour(2);
        brewer.brew(100);
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(brewer.getBlockPos(), brewer.getBlockState(), brewer.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof PourOverBrewerBlockEntity, "reloads as a brewer");
        PourOverBrewerBlockEntity copy = (PourOverBrewerBlockEntity) loaded;
        helper.assertTrue(ItemStack.matches(copy.grounds(), brewer.grounds()), "saved grounds");
        helper.assertTrue(copy.hasFilter(), "saved filter");
        helper.assertValueEqual(copy.pours(), 2, "saved water");
        helper.assertValueEqual(copy.seconds(), brewer.seconds(), "saved progress");

        drainThrough(helper, brewer);
        brewer.serve();
        copy = (PourOverBrewerBlockEntity) BlockEntity.loadStatic(brewer.getBlockPos(), brewer.getBlockState(),
                brewer.saveWithFullMetadata(registries), registries);
        helper.assertValueEqual(copy.cups(), brewer.cups(), "saved cups left");
        helper.assertValueEqual(copy.serve().map(c -> c.get(ModDataComponents.BATCH.get())), brewer.serve().map(c -> c.get(ModDataComponents.BATCH.get())),
                "same coffee after reloading");
        helper.succeed();
    }

    private static void breakingBrewerDropsDryGrounds(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        brewer.addGrounds(groundCoffee(3));
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        helper.assertTrue(drops(helper).stream().anyMatch(s -> ItemStack.matches(s, groundCoffee(3))), "dropped the grounds");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(Items.PAPER)), "dropped the dry filter");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.POUR_OVER_BREWER.get())), "dropped the brewer");
        helper.succeed();
    }

    private static void brewedBatchSurvivesSaving(GameTestHelper helper) {
        ItemStack cup = new ItemStack(ModItems.BREWED_COFFEE.get());
        cup.set(ModDataComponents.BATCH.get(), BREWED);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, cup).getOrThrow()).getOrThrow();
        helper.assertValueEqual(loaded.get(ModDataComponents.BATCH.get()), BREWED, "saved brew");

        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, cup);
            helper.assertValueEqual(ItemStack.STREAM_CODEC.decode(buffer).get(ModDataComponents.BATCH.get()), BREWED, "brew received by the client");
            helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static void brewedTooltipIsTranslated(GameTestHelper helper) {
        Language language = Language.getInstance();
        List<Component> lines = CoffeeTooltip.lines(BREWED, false, true);
        for (Component line : lines) {
            helper.assertTrue(allTranslated(line, language), "untranslated tooltip line " + line);
        }
        long seconds = Math.round(BREWED.brew().orElseThrow().seconds());
        helper.assertValueEqual(lines.getFirst().getString(),
                String.format(java.util.Locale.ROOT, "Pour-over: 15 g to 250 ml (1:16.7), %d:%02d", seconds / 60, seconds % 60), "brew line");
        helper.assertTrue(lines.stream().noneMatch(line -> line.getString().startsWith("Moisture")), "no bean moisture on a cup");
        for (Item item : List.of(ModItems.COFFEE_CUP.get(), ModItems.BREWED_COFFEE.get(), ModItems.POUR_OVER_BREWER.get())) {
            helper.assertTrue(language.has(item.getDescriptionId()), item + " has a name");
        }
        for (String key : List.of("no_filter", "has_filter", "no_grounds", "add_water", "filter_full", "wet", "no_room", "no_room_bucket", "serve_first",
                "dripping", "ready", "filter")) {
            helper.assertTrue(language.has("coffeebarista.brew." + key), "message " + key);
        }
        helper.succeed();
    }

    private static void brewerAndCupRecipesLoad(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        ItemStack p = new ItemStack(Items.SPRUCE_PLANKS);
        ItemStack g = new ItemStack(Items.GLASS);
        CraftingInput brewer = CraftingInput.of(3, 3, List.of(g, ItemStack.EMPTY, g, ItemStack.EMPTY, p, ItemStack.EMPTY, g, g, g));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, brewer, helper.getLevel()).orElseThrow().value().assemble(brewer, helper.getLevel().registryAccess())
                .is(ModItems.POUR_OVER_BREWER.get()), "crafts a brewer");
        ItemStack b = new ItemStack(Items.BRICK);
        CraftingInput cups = CraftingInput.of(3, 2, List.of(b, ItemStack.EMPTY, b, ItemStack.EMPTY, b, ItemStack.EMPTY));
        // The cup's pattern is vanilla's flower pot pattern, and 1.21.1 hands a crafting grid whichever of the two it lists
        // first, so look the cup recipe up by its id instead of by the grid
        var cupRecipe = recipes.byKey(id("coffee_cup")).orElseThrow();
        helper.assertTrue(cupRecipe.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe crafting
                && crafting.matches(cups, helper.getLevel()), "bricks fit the cup recipe");
        ItemStack made = ((net.minecraft.world.item.crafting.CraftingRecipe) cupRecipe.value()).assemble(cups, helper.getLevel().registryAccess());
        helper.assertTrue(made.is(ModItems.COFFEE_CUP.get()) && made.getCount() == 2, "bricks make two cups, got " + made);
        helper.succeed();
    }
}
