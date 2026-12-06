package com.wally.coffee.gametest;

import java.util.List;
import com.wally.coffee.drying.DryingRackBlock;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// The drying rack and hulling
final class DryingGameTests {
    private DryingGameTests() {}

    static void addTests() {
        test("rack_takes_cherries_and_returns_untouched_ones", DryingGameTests::rackReturnsUntouchedCherries);
        test("rack_dries_cherries_into_a_batch", DryingGameTests::rackDriesCherries);
        test("rack_ticks_on_its_own", DryingGameTests::rackTicks);
        test("rack_survives_saving", DryingGameTests::rackSurvivesSaving);
        test("breaking_rack_drops_cherries", DryingGameTests::breakingRackDropsCherries);
        test("hulling_makes_green_coffee", DryingGameTests::hullingMakesGreenCoffee);
        test("rack_recipe_loads", DryingGameTests::rackRecipeLoads);
        test("loupe_does_not_take_from_the_rack", DryingGameTests::loupeDoesNotTakeFromTheRack);
    }

    static DryingRackBlockEntity rack(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(PLANT, ModBlocks.DRYING_RACK.get());
        return GameTestSupport.blockEntity(helper, PLANT, DryingRackBlockEntity.class);
    }

    static DryingRackBlock.Contents shown(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(DryingRackBlock.CONTENTS);
    }

    // Dries in one-minute steps until the first lot is ready
    static void dryUntilReady(GameTestHelper helper, DryingRackBlockEntity rack) {
        for (int i = 0; i < 200 && shown(helper) != DryingRackBlock.Contents.READY; i++) {
            rack.dry(SUNNY, 1200);
        }
        helper.assertValueEqual(shown(helper), DryingRackBlock.Contents.READY, "rack shows ready");
    }

    private static void rackReturnsUntouchedCherries(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, fineCherries(20));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "one lot of sixteen taken");
        helper.assertValueEqual(shown(helper), DryingRackBlock.Contents.DRYING, "rack shows drying");
        helper.assertTrue(rack.take(false).isEmpty(), "fresh cherries are not ready");
        ItemStack back = rack.take(true).orElseThrow();
        helper.assertTrue(ItemStack.matches(back, fineCherries(16)), "same cherries come back, genetics and all");
        helper.assertValueEqual(shown(helper), DryingRackBlock.Contents.EMPTY, "rack shows empty");
        helper.assertValueEqual(rack.add(greenCoffee(BATCH)), 0, "green coffee can't go on the rack");
        helper.assertValueEqual(rack.add(new ItemStack(ModItems.ARABICA_BEANS.get())), 0, "beans can't go on the rack");
        for (int i = 0; i < DryingRackBlockEntity.SLOTS; i++) {
            helper.assertValueEqual(rack.add(fineCherries(1)), 1, "slot filled");
        }
        helper.assertValueEqual(rack.add(fineCherries(1)), 0, "full rack takes no more");
        helper.succeed();
    }

    private static void loupeDoesNotTakeFromTheRack(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(16));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(rack.lots().size(), 1, "lot still on the rack");
        helper.succeed();
    }

    private static void rackDriesCherries(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(5));
        dryUntilReady(helper, rack);
        helper.useBlock(PLANT, helper.makeMockPlayer(GameType.SURVIVAL));
        ItemStack dried = drops(helper).stream().filter(s -> s.is(ModItems.DRIED_CHERRIES.get())).findFirst().orElseThrow();
        helper.assertValueEqual(dried.getCount(), 5, "dried cherries");
        helper.assertTrue(!dried.has(ModDataComponents.GENETICS.get()), "dried cherries are no longer planting stock");
        CoffeeBatch batch = dried.get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(batch.species(), Species.ARABICA, "species");
        helper.assertValueEqual(batch.grade(), FruitGrade.FINE, "grade kept when taken off in time");
        helper.assertTrue(batch.moisture() <= 12.5 && batch.moisture() >= 10, "ideal moisture, was " + batch.moisture());

        // Back on the rack it carries on from there
        helper.assertValueEqual(rack.add(dried), 5, "dried cherries go back on");
        helper.assertValueEqual(rack.lots().getFirst().state().moisture, batch.moisture(), "resumed moisture");
        helper.assertTrue(ItemStack.matches(rack.take(false).orElseThrow(), dried), "unchanged lot comes back as it was");
        helper.succeed();
    }

    private static void rackTicks(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(1));
        double fresh = rack.lots().getFirst().state().moisture;
        helper.runAfterDelay(DryingRackBlockEntity.STEP_TICKS * 3, () -> {
            helper.assertTrue(rack.lots().getFirst().state().moisture < fresh, "moisture fell");
            helper.succeed();
        });
    }

    private static void rackSurvivesSaving(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(7));
        rack.dry(SUNNY, 6000);
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(rack.getBlockPos(), rack.getBlockState(), rack.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof DryingRackBlockEntity, "reloads as a drying rack");
        DryingRackBlockEntity.Lot saved = ((DryingRackBlockEntity) loaded).lots().getFirst();
        DryingRackBlockEntity.Lot original = rack.lots().getFirst();
        helper.assertTrue(ItemStack.matches(saved.cherries(), original.cherries()), "saved cherries");
        helper.assertValueEqual(saved.state().moisture, original.state().moisture, "saved moisture");
        helper.assertValueEqual(saved.state().lowestMoisture, original.state().lowestMoisture, "saved lowest moisture");
        helper.assertValueEqual(saved.state().spoilage, original.state().spoilage, "saved spoilage");
        helper.succeed();
    }

    private static void breakingRackDropsCherries(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(3));
        rack.dry(SUNNY, 12000);
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.DRIED_CHERRIES.get()) && s.getCount() == 3), "dropped the lot");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.DRYING_RACK.get())), "dropped the rack");
        helper.succeed();
    }

    private static void hullingMakesGreenCoffee(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        rack.add(fineCherries(1));
        dryUntilReady(helper, rack);
        ItemStack dried = rack.take(false).orElseThrow();
        CraftingInput input = CraftingInput.of(1, 1, List.of(dried));
        var recipes = helper.getLevel().getServer().getRecipeManager();
        ItemStack green = recipes.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(green.is(ModItems.GREEN_COFFEE.get()) && green.getCount() == 2, "two green coffee");
        helper.assertValueEqual(green.get(ModDataComponents.BATCH.get()), dried.get(ModDataComponents.BATCH.get()), "batch carried over");
        helper.assertTrue(!green.has(ModDataComponents.DRYING.get()), "drying history left behind");

        ItemStack wet = dried.copy();
        wet.set(ModDataComponents.BATCH.get(), dried.get(ModDataComponents.BATCH.get()).withMoisture(30));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 1, List.of(wet)), helper.getLevel()).isEmpty(),
                "wet cherries can't be hulled");
        helper.succeed();
    }

    private static void rackRecipeLoads(GameTestHelper helper) {
        ItemStack stick = new ItemStack(Items.STICK);
        ItemStack plank = new ItemStack(Items.OAK_PLANKS);
        CraftingInput input = CraftingInput.of(3, 3, List.of(stick, stick, stick, plank, plank, plank, stick, ItemStack.EMPTY, stick));
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.orElseThrow().value().assemble(input, helper.getLevel().registryAccess()).is(ModItems.DRYING_RACK.get()), "crafts a drying rack");
        helper.succeed();
    }
}
