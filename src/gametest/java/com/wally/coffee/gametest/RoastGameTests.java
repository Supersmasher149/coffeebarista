package com.wally.coffee.gametest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import io.netty.buffer.Unpooled;
import com.wally.coffee.roast.RoastingPanBlock;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.batch.CoffeeText;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastSimulator;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// The roasting pan
final class RoastGameTests {
    private RoastGameTests() {}

    static void addTests() {
        test("pan_takes_one_charge_of_green_coffee", RoastGameTests::panTakesOneCharge);
        test("pan_heat_comes_from_below", RoastGameTests::panHeatComesFromBelow);
        test("pan_roasts_green_coffee", RoastGameTests::panRoastsGreenCoffee);
        test("pan_ticks_over_a_campfire", RoastGameTests::panTicksOverACampfire);
        test("pan_survives_saving", RoastGameTests::panSurvivesSaving);
        test("breaking_pan_drops_beans", RoastGameTests::breakingPanDropsBeans);
        test("loupe_does_not_empty_the_pan", RoastGameTests::loupeDoesNotEmptyThePan);
        test("roasted_batch_survives_saving", RoastGameTests::roastedBatchSurvivesSaving);
        test("roasted_tooltip_is_translated", RoastGameTests::roastedTooltipIsTranslated);
        test("pan_recipe_loads", RoastGameTests::panRecipeLoads);
        test("pan_tops_up_by_hand", RoastGameTests::panTopsUpByHand);
        test("wrong_coffee_explains_itself", RoastGameTests::wrongCoffeeExplainsItself);
    }

    static RoastingPanBlockEntity pan(GameTestHelper helper, BlockState below) {
        helper.setBlock(GROUND, below);
        helper.setBlock(PLANT, ModBlocks.ROASTING_PAN.get());
        return GameTestSupport.blockEntity(helper, PLANT, RoastingPanBlockEntity.class);
    }

    static RoastingPanBlock.Contents panShows(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(RoastingPanBlock.CONTENTS);
    }

    // Roasts at medium heat, a tick at a time, until the pan shows {@code contents}
    static void roastUntil(GameTestHelper helper, RoastingPanBlockEntity pan, RoastingPanBlock.Contents contents) {
        for (int i = 0; i < 10 * 60 * 20 && panShows(helper) != contents; i++) {
            pan.heat(RoastHeat.MEDIUM.level(), 1);
        }
        helper.assertValueEqual(panShows(helper), contents, "pan shows");
    }

    private static void panTakesOneCharge(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, green(20));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "one charge of sixteen taken");
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.DRYING, "pan shows beans");
        helper.assertValueEqual(pan.add(green(1)), 0, "a loaded pan takes no more");

        // Holding use repeats it: green coffee on a loaded pan must neither add more nor take the beans off
        for (int i = 0; i < 3; i++) {
            helper.useBlock(PLANT, player);
        }
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "green coffee kept while the pan is loaded");
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.DRYING, "still roasting after repeated use");
        helper.assertTrue(drops(helper).isEmpty(), "nothing taken off");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.DRYING, "another item doesn't end the roast");

        // Cold beans taken straight back off are the same green coffee
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.EMPTY, "pan shows empty");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> ItemStack.matches(s, green(16))), "green coffee came back unchanged");

        helper.assertValueEqual(pan.add(fineCherries(4)), 0, "cherries can't be roasted");
        ItemStack roasted = new ItemStack(ModItems.ROASTED_COFFEE.get());
        roasted.set(ModDataComponents.BATCH.get(), GREEN.withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.5)));
        helper.assertValueEqual(pan.add(roasted), 0, "roasted coffee can't be roasted again");
        ItemStack mislabelled = green(1);
        mislabelled.set(ModDataComponents.BATCH.get(), GREEN.withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.5)));
        helper.assertValueEqual(pan.add(mislabelled), 0, "green coffee carrying a roast is refused");
        helper.succeed();
    }

    private static void panHeatComesFromBelow(GameTestHelper helper) {
        BlockPos pan = helper.absolutePos(PLANT);
        Map<BlockState, RoastHeat> cases = new LinkedHashMap<>();
        cases.put(Blocks.STONE.defaultBlockState(), RoastHeat.OFF);
        cases.put(Blocks.MAGMA_BLOCK.defaultBlockState(), RoastHeat.LOW);
        cases.put(Blocks.CAMPFIRE.defaultBlockState(), RoastHeat.MEDIUM);
        cases.put(Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), RoastHeat.OFF);
        cases.put(Blocks.SOUL_CAMPFIRE.defaultBlockState(), RoastHeat.HIGH);
        cases.put(Blocks.LAVA.defaultBlockState(), RoastHeat.SEARING);
        cases.forEach((below, heat) -> {
            helper.setBlock(GROUND, below);
            helper.assertValueEqual(RoastingPanBlockEntity.heatBelow(helper.getLevel(), pan), heat, below.toString());
        });
        helper.succeed();
    }

    private static void panRoastsGreenCoffee(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        pan.add(green(5));
        roastUntil(helper, pan, RoastingPanBlock.Contents.BROWNING);
        roastUntil(helper, pan, RoastingPanBlock.Contents.FIRST_CRACK);
        roastUntil(helper, pan, RoastingPanBlock.Contents.DEVELOPING);
        helper.useBlock(PLANT, helper.makeMockPlayer(GameType.SURVIVAL));
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.EMPTY, "pan emptied");
        ItemStack roasted = drops(helper).stream().filter(s -> s.is(ModItems.ROASTED_COFFEE.get())).findFirst().orElseThrow();
        helper.assertValueEqual(roasted.getCount(), 5, "roasted coffee");
        CoffeeBatch batch = roasted.get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(batch.roast().orElseThrow().outcome(), RoastOutcome.MEDIUM, "medium roast when taken off after first crack");
        helper.assertValueEqual(batch.species(), Species.ARABICA, "species");
        helper.assertValueEqual(batch.sourceGrade(), FruitGrade.FINE, "source grade");
        helper.assertValueEqual(batch.grade(), FruitGrade.FINE, "grade kept by a good roast");
        helper.assertTrue(batch.moisture() < 3, "roasted dry, was " + batch.moisture());

        // Left on, the next charge burns
        pan.add(green(1));
        roastUntil(helper, pan, RoastingPanBlock.Contents.SMOKING);
        CoffeeBatch burnt = pan.take().orElseThrow().get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(burnt.roast().orElseThrow().defect(), RoastDefect.BURNT, "burnt");
        helper.assertValueEqual(burnt.grade(), FruitGrade.DEFECTIVE, "burnt coffee is defective");
        helper.succeed();
    }

    private static void panTicksOverACampfire(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.CAMPFIRE.defaultBlockState());
        pan.add(green(1));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(pan.roast().beanTemperature > RoastSimulator.AMBIENT + 5, "beans warmed to " + pan.roast().beanTemperature);
            helper.assertTrue(pan.roast().ticks >= 35, "one step a tick, took " + pan.roast().ticks);
            helper.succeed();
        });
    }

    private static void panSurvivesSaving(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        pan.add(green(7));
        pan.heat(RoastHeat.MEDIUM.level(), 70 * 20);
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(pan.getBlockPos(), pan.getBlockState(), pan.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof RoastingPanBlockEntity, "reloads as a roasting pan");
        RoastingPanBlockEntity copy = (RoastingPanBlockEntity) loaded;
        helper.assertTrue(ItemStack.matches(copy.beans(), pan.beans()), "saved beans");
        helper.assertValueEqual(copy.roast().beanTemperature, pan.roast().beanTemperature, "saved temperature");
        helper.assertValueEqual(copy.roast().firstCrackTick, pan.roast().firstCrackTick, "saved first crack");
        helper.assertValueEqual(copy.preview(), pan.preview(), "same roast so far");

        BlockEntity empty = BlockEntity.loadStatic(pan.getBlockPos(), pan.getBlockState(),
                new RoastingPanBlockEntity(pan.getBlockPos(), pan.getBlockState()).saveWithFullMetadata(registries), registries);
        helper.assertTrue(((RoastingPanBlockEntity) empty).isEmpty(), "an empty pan reloads empty");
        helper.succeed();
    }

    private static void breakingPanDropsBeans(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        pan.add(green(3));
        roastUntil(helper, pan, RoastingPanBlock.Contents.DEVELOPING);
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.ROASTED_COFFEE.get()) && s.getCount() == 3), "dropped the beans");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.ROASTING_PAN.get())), "dropped the pan");
        helper.succeed();
    }

    private static void loupeDoesNotEmptyThePan(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        pan.add(green(2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        helper.useBlock(PLANT, player);
        helper.assertTrue(!pan.isEmpty(), "beans still in the pan");
        helper.succeed();
    }

    private static void roastedBatchSurvivesSaving(GameTestHelper helper) {
        ItemStack roasted = new ItemStack(ModItems.ROASTED_COFFEE.get(), 3);
        roasted.set(ModDataComponents.BATCH.get(), ROASTED);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, roasted).getOrThrow()).getOrThrow();
        helper.assertValueEqual(loaded.get(ModDataComponents.BATCH.get()), ROASTED, "saved roast");

        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, roasted);
            helper.assertValueEqual(ItemStack.STREAM_CODEC.decode(buffer).get(ModDataComponents.BATCH.get()), ROASTED, "roast received by the client");
            helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static void roastedTooltipIsTranslated(GameTestHelper helper) {
        Language language = Language.getInstance();
        CoffeeBatch burnt = BATCH.withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4.5)).adjustQuality(-60);
        for (CoffeeBatch batch : List.of(ROASTED, burnt)) {
            for (Component line : CoffeeTooltip.lines(batch, false, true)) {
                helper.assertTrue(allTranslated(line, language), "untranslated tooltip line " + line);
            }
        }
        helper.assertValueEqual(CoffeeTooltip.lines(ROASTED, false, true).getFirst().getString(), "Medium roast", "roast line");
        helper.assertValueEqual(CoffeeTooltip.lines(burnt, false, true).getFirst().getString(), "Defective roast (burnt)", "defect line");
        for (RoastingPanBlock.Contents contents : RoastingPanBlock.Contents.values()) {
            if (contents != RoastingPanBlock.Contents.EMPTY) {
                var phase = com.wally.coffee.sim.roast.RoastPhase.valueOf(contents.name());
                helper.assertTrue(allTranslated(CoffeeText.roastPhase(phase), language), "phase " + phase.id());
            }
        }
        for (RoastHeat heat : RoastHeat.values()) {
            helper.assertTrue(allTranslated(CoffeeText.roastHeat(heat), language), "heat " + heat.id());
        }
        helper.assertTrue(language.has(ModItems.ROASTED_COFFEE.get().getDescriptionId()), "roasted coffee has a name");
        helper.assertTrue(language.has(ModBlocks.ROASTING_PAN.get().getDescriptionId()), "the pan has a name");
        helper.succeed();
    }

    private static void panRecipeLoads(GameTestHelper helper) {
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        CraftingInput input = CraftingInput.of(3, 2, List.of(iron, ItemStack.EMPTY, iron, iron, iron, new ItemStack(Items.STICK)));
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.orElseThrow().value().assemble(input, helper.getLevel().registryAccess()).is(ModItems.ROASTING_PAN.get()), "crafts a roasting pan");
        helper.succeed();
    }

    // More of the same green coffee tops a charge up by hand, as a hopper does, until it is full
    private static void panTopsUpByHand(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, green(5));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(pan.beans().getCount(), 5, "first handful");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, green(20));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(pan.beans().getCount(), 16, "topped up to a full charge");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 9, "only what fitted was taken");
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.DRYING, "still roasting");
        helper.succeed();
    }

    // Coffee from the wrong step is refused with a message saying where it goes, and the tutorial text exists
    private static void wrongCoffeeExplainsItself(GameTestHelper helper) {
        Language language = Language.getInstance();
        ItemStack dried = new ItemStack(ModItems.DRIED_CHERRIES.get());
        dried.set(ModDataComponents.BATCH.get(), BATCH.withMoisture(30));
        helper.assertValueEqual(RoastingPanBlock.earlierStep(new ItemStack(ModItems.ARABICA_BEANS.get())),
                java.util.Optional.of("coffeebarista.roast.planting_beans"), "planting beans");
        helper.assertValueEqual(RoastingPanBlock.earlierStep(dried), java.util.Optional.of("coffeebarista.roast.dried_cherries"), "dried cherries");
        helper.assertValueEqual(RoastingPanBlock.earlierStep(fineCherries(1)), java.util.Optional.of("coffeebarista.roast.fresh_cherries"), "cherries");
        helper.assertValueEqual(RoastingPanBlock.earlierStep(green(1)), java.util.Optional.empty(), "green coffee is not from an earlier step");
        for (String key : java.util.List.of("roast.planting_beans", "roast.dried_cherries", "roast.fresh_cherries", "roast.not_green",
                "roast.already_roasted", "grind.not_roasted", "grind.already_ground", "loupe.advice.water", "loupe.advice.nutrients",
                "loupe.advice.diseased", "loupe.advice.partner", "loupe.advice.scorch", "drying.eta_shade", "genetics.partner")) {
            helper.assertTrue(language.has("coffeebarista." + key), key + " is translated");
        }

        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.ARABICA_BEANS.get(), 3));
        helper.useBlock(PLANT, player);
        helper.assertTrue(pan.isEmpty(), "planting beans don't go in the pan");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "and stay in hand");

        // Only the species that can't pollinate itself warns about partners on its beans
        helper.assertValueEqual(CoffeeText.genetics(com.wally.coffee.sim.plant.Genetics.defaults(com.wally.coffee.sim.plant.Species.ROBUSTA)).size(), 4, "robusta warns");
        helper.assertValueEqual(CoffeeText.genetics(com.wally.coffee.sim.plant.Genetics.defaults(com.wally.coffee.sim.plant.Species.ARABICA)).size(), 3, "arabica doesn't");
        helper.succeed();
    }
}
