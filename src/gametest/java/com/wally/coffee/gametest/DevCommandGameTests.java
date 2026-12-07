package com.wally.coffee.gametest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingStatus;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.PlantCondition;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.RoastOutcome;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import static com.wally.coffee.gametest.GameTestSupport.*;

// The dev-only /coffeebarista dev command (gametest source set, so never in the jar): each subcommand once, run the way a
// player with cheats on runs it, looking at the block
final class DevCommandGameTests {
    private DevCommandGameTests() {}

    static void addTests() {
        test("dev_plant_sets_stage_and_condition", DevCommandGameTests::plantSetsStageAndCondition);
        test("dev_plant_genetics_sets_the_traits", DevCommandGameTests::plantGeneticsSetsTheTraits);
        test("dev_give_builds_valid_batches", DevCommandGameTests::giveBuildsValidBatches);
        test("dev_station_finish_completes_each_station", DevCommandGameTests::stationFinishCompletesEachStation);
        test("dev_environment_reports_the_surroundings", DevCommandGameTests::environmentReportsTheSurroundings);
        test("dev_command_needs_permission_and_completes", DevCommandGameTests::needsPermissionAndCompletes);
    }

    // A player a block below looking straight down at the block, with cheats (permission level 2) unless said otherwise
    @SuppressWarnings("removal")
    private static ServerPlayer lookingAt(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos target = helper.absolutePos(PLANT);
        player.setPos(target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5);
        player.setXRot(90);
        return player;
    }

    private static CommandSourceStack source(ServerPlayer player, List<String> replies, LevelBasedPermissionSet permission) {
        CommandSource collector = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                replies.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        return player.createCommandSourceStack().withSource(collector).withPermission(permission);
    }

    // Runs `/coffeebarista dev <arguments>` and returns its one reply
    private static String run(GameTestHelper helper, ServerPlayer player, String arguments) {
        List<String> replies = new ArrayList<>();
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        try {
            dispatcher.execute("coffeebarista dev " + arguments, source(player, replies, LevelBasedPermissionSet.GAMEMASTER));
        } catch (CommandSyntaxException e) {
            throw helper.assertionException("'" + arguments + "' failed: " + e.getMessage());
        }
        helper.assertValueEqual(replies.size(), 1, "'" + arguments + "' gives one reply: " + replies);
        helper.assertTrue(!replies.getFirst().isBlank(), "'" + arguments + "' says what it did");
        return replies.getFirst();
    }

    private static void plantSetsStageAndCondition(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = PlantGameTests.plant(helper);
        ServerPlayer player = lookingAt(helper);
        BlockPos pos = helper.absolutePos(PLANT);
        for (GrowthStage stage : GrowthStage.values()) {
            run(helper, player, "plant " + stage.id());
            helper.assertValueEqual(entity.plant().stage, stage, "stage " + stage.id());
            helper.assertValueEqual(helper.getLevel().getBlockState(pos).getValue(CoffeePlantBlock.STAGE).name(), stage.name(), "block shows it");
        }
        run(helper, player, "plant ripe wilting");
        helper.assertValueEqual(entity.plant().stage, GrowthStage.RIPE, "ripe");
        helper.assertValueEqual(entity.plant().condition(), PlantCondition.WILTING, "wilting");
        helper.assertValueEqual(helper.getLevel().getBlockState(pos).getValue(CoffeePlantBlock.CONDITION), CoffeePlantBlock.Condition.WILTING, "block shows wilting");
        run(helper, player, "plant green diseased");
        helper.assertValueEqual(entity.plant().condition(), PlantCondition.DISEASED, "diseased");
        run(helper, player, "plant overripe healthy");
        helper.assertValueEqual(entity.plant().condition(), PlantCondition.HEALTHY, "healthy again");
        helper.succeed();
    }

    private static void plantGeneticsSetsTheTraits(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = PlantGameTests.plant(helper);
        run(helper, lookingAt(helper), "plant genetics 10 9 8 7 6 5");
        var genetics = entity.genetics();
        helper.assertValueEqual(List.of(genetics.vigor(), genetics.yield(), genetics.quality(), genetics.droughtTolerance(),
                genetics.temperatureTolerance(), genetics.diseaseResistance()), List.of(10, 9, 8, 7, 6, 5), "traits");
        helper.assertValueEqual(genetics.species(), Species.ARABICA, "species is kept");
        helper.succeed();
    }

    private static ItemStack given(ServerPlayer player, net.minecraft.world.item.Item item) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(item)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void giveBuildsValidBatches(GameTestHelper helper) {
        ServerPlayer player = lookingAt(helper);
        run(helper, player, "give green_coffee 16 quality=85 moisture=11 grade=fine species=robusta");
        ItemStack green = given(player, ModItems.GREEN_COFFEE.get());
        helper.assertValueEqual(green.getCount(), 16, "count");
        CoffeeBatch batch = green.get(ModDataComponents.BATCH.get());
        helper.assertTrue(batch != null, "green coffee carries a batch");
        helper.assertValueEqual(batch.species(), Species.ROBUSTA, "species");
        helper.assertValueEqual(batch.sourceGrade(), FruitGrade.FINE, "grade");
        helper.assertValueEqual(batch.quality(), 85.0, "quality");
        helper.assertValueEqual(batch.moisture(), 11.0, "moisture");
        helper.assertTrue(batch.roast().isEmpty(), "green coffee isn't roasted");

        run(helper, player, "give roasted_coffee 16 roast=medium quality=70");
        CoffeeBatch roasted = given(player, ModItems.ROASTED_COFFEE.get()).get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(roasted.roast().orElseThrow().outcome(), RoastOutcome.MEDIUM, "roast");
        helper.assertValueEqual(roasted.quality(), 70.0, "roasted quality");
        helper.assertTrue(roasted.grind().isEmpty(), "not ground");

        run(helper, player, "give ground_coffee 4 grind=medium");
        CoffeeBatch ground = given(player, ModItems.GROUND_COFFEE.get()).get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(ground.grind().orElseThrow().size(), GrindSize.MEDIUM, "grind");
        helper.assertTrue(ground.roast().isPresent(), "grounds are roasted too");
        helper.assertTrue(PourOverBrewerBlockEntity.brewable(given(player, ModItems.GROUND_COFFEE.get())).isPresent(), "a brewer takes them");

        run(helper, player, "give brewed_coffee 2");
        CoffeeBatch brewed = given(player, ModItems.BREWED_COFFEE.get()).get(ModDataComponents.BATCH.get());
        helper.assertTrue(brewed.extraction().isPresent(), "a cup is measured");

        run(helper, player, "give arabica_cherries 8 grade=specialty");
        helper.assertValueEqual(given(player, ModItems.ARABICA_CHERRIES.get()).get(ModDataComponents.FRUIT_QUALITY.get()), FruitGrade.SPECIALTY, "cherry grade");

        // Bad options are refused, with nothing given
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        for (String bad : List.of("give green_coffee 1 quality=101", "give green_coffee 1 roast=dark", "give green_coffee 1 quality", "give nonsense 1",
                "give green_coffee 1 grade=superb")) {
            try {
                dispatcher.execute("coffeebarista dev " + bad, source(player, new ArrayList<>(), LevelBasedPermissionSet.GAMEMASTER));
                helper.fail("'" + bad + "' should be refused");
            } catch (CommandSyntaxException expected) {
                // refused
            }
        }
        helper.succeed();
    }

    private static void stationFinishCompletesEachStation(GameTestHelper helper) {
        ServerPlayer player = lookingAt(helper);

        DryingRackBlockEntity rack = DryingGameTests.rack(helper);
        rack.add(fineCherries(4));
        helper.assertTrue(rack.lots().getFirst().status() == DryingStatus.DRYING, "the cherries start wet");
        run(helper, player, "station finish");
        helper.assertValueEqual(rack.lots().getFirst().status(), DryingStatus.DRIED, "lot dried to the ideal window");
        helper.assertValueEqual(DryingGameTests.shown(helper), com.wally.coffee.drying.DryingRackBlock.Contents.READY, "rack shows ready");

        RoastingPanBlockEntity pan = RoastGameTests.pan(helper, Blocks.STONE.defaultBlockState());
        pan.add(green(8));
        run(helper, player, "station finish");
        helper.assertValueEqual(pan.preview().orElseThrow().outcome(), RoastOutcome.MEDIUM, "pan roasted to medium");
        run(helper, player, "station finish dark");
        helper.assertValueEqual(pan.preview().orElseThrow().outcome(), RoastOutcome.DARK, "pan roasted on to dark");

        PourOverBrewerBlockEntity brewer = BrewGameTests.filteredBrewer(helper);
        brewer.addGrounds(groundCoffee(2));
        helper.assertTrue(brewer.pour(2), "water goes on");
        helper.assertValueEqual(brewer.stage(), PourOverBrewerBlock.Stage.BREWING, "brewing");
        run(helper, player, "station finish");
        helper.assertValueEqual(brewer.stage(), PourOverBrewerBlock.Stage.READY, "brew drawn down");
        helper.assertValueEqual(BrewGameTests.brewerShows(helper), PourOverBrewerBlock.Stage.READY, "carafe shows ready");
        helper.succeed();
    }

    private static void environmentReportsTheSurroundings(GameTestHelper helper) {
        PlantGameTests.plant(helper);
        ServerPlayer player = lookingAt(helper);
        String plant = run(helper, player, "environment");
        helper.assertTrue(plant.contains("Plant environment") && plant.contains("altitude") && plant.contains("soil normal"), "plant readout: " + plant);
        DryingGameTests.rack(helper);
        String rack = run(helper, player, "environment");
        helper.assertTrue(rack.contains("Rack conditions") && rack.contains("humidity"), "rack readout: " + rack);
        helper.succeed();
    }

    private static void needsPermissionAndCompletes(GameTestHelper helper) {
        PlantGameTests.plant(helper);
        ServerPlayer player = lookingAt(helper);
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        try {
            dispatcher.execute("coffeebarista dev plant ripe", source(player, new ArrayList<>(), LevelBasedPermissionSet.ALL));
            helper.fail("a player without cheats must not run it");
        } catch (CommandSyntaxException expected) {
            // refused
        }
        helper.assertTrue(helper.getBlockEntity(PLANT, CoffeePlantBlockEntity.class).plant().stage != GrowthStage.RIPE, "nothing changed");

        CommandSourceStack cheats = source(player, new ArrayList<>(), LevelBasedPermissionSet.GAMEMASTER);
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev ").containsAll(List.of("plant", "give", "station", "environment")), "subcommands complete");
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev plant ").containsAll(List.of("genetics", "seed", "ripe")), "stages complete");
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev plant ripe ").containsAll(List.of("healthy", "wilting", "diseased")), "conditions complete");
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev give gr").contains("green_coffee"), "items complete");
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev give roasted_coffee 4 ").containsAll(List.of("quality=", "roast=")), "option keys complete");
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev give roasted_coffee 4 quality=70 roast=").containsAll(List.of("light", "medium", "dark")), "option values complete");
        helper.assertTrue(suggestions(dispatcher, cheats, "coffeebarista dev station finish ").containsAll(List.of("light", "medium", "dark")), "roasts complete");
        helper.succeed();
    }

    private static List<String> suggestions(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher, CommandSourceStack source, String input) {
        return dispatcher.getCompletionSuggestions(dispatcher.parse(input, source)).join().getList().stream()
                .map(com.mojang.brigadier.suggestion.Suggestion::getText).toList();
    }
}
