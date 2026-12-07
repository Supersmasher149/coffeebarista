package com.wally.coffee.gametest;

import static com.wally.coffee.gametest.GameTestSupport.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.world.EnvironmentSampler;
import com.wally.coffee.grind.HandGrinderBlockEntity;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.roast.RoastingPanBlock;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.station.StationBlockEntity;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastPhase;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

// Hoppers and pipes working the stations, and how much the mod's ticking costs. Registered by CoffeeBaristaGameTests.
final class AutomationGameTests {
    private static final BlockPos ABOVE = PLANT.above();

    private AutomationGameTests() {}

    static void addTests() {
        test("stations_offer_an_item_handler", AutomationGameTests::stationsOfferAnItemHandler);
        test("every_station_type_has_the_item_capability", AutomationGameTests::everyStationTypeHasTheItemCapability);
        test("station_handler_follows_transactions", AutomationGameTests::stationHandlerFollowsTransactions);
        test("hoppers_fill_and_empty_the_rack", 600, AutomationGameTests::hoppersFillAndEmptyTheRack);
        test("hoppers_fill_and_empty_the_pan", 600, AutomationGameTests::hoppersFillAndEmptyThePan);
        test("hoppers_fill_the_grinder_and_catch_the_grounds", 600, AutomationGameTests::hoppersFillTheGrinderAndCatchTheGrounds);
        test("hoppers_run_the_brewer", 600, AutomationGameTests::hoppersRunTheBrewer);
        test("hopper_loads_a_filter", AutomationGameTests::hopperLoadsAFilter);
        test("station_output_goes_to_an_empty_hand", AutomationGameTests::stationOutputGoesToAnEmptyHand);
        test("pollen_reaches_mature_neighbours", AutomationGameTests::pollenReachesMatureNeighbours);
        test("many_plants_and_stations_tick_quickly", AutomationGameTests::manyPlantsAndStationsTickQuickly);
    }

    // A hopper pointing down, holding the given stacks from its first slot on
    private static HopperBlockEntity hopper(GameTestHelper helper, BlockPos pos, ItemStack... stacks) {
        helper.setBlock(pos, Blocks.HOPPER);
        HopperBlockEntity hopper = helper.getBlockEntity(pos, HopperBlockEntity.class);
        for (int i = 0; i < stacks.length; i++) {
            hopper.setItem(i, stacks[i]);
        }
        return hopper;
    }

    private static List<ItemStack> contents(HopperBlockEntity hopper) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < hopper.getContainerSize(); i++) {
            if (!hopper.getItem(i).isEmpty()) {
                stacks.add(hopper.getItem(i));
            }
        }
        return stacks;
    }

    private static int count(HopperBlockEntity hopper, Item item) {
        return contents(hopper).stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static <T extends StationBlockEntity<?>> T station(GameTestHelper helper, Block block, Class<T> type) {
        helper.setBlock(PLANT, block);
        return helper.getBlockEntity(PLANT, type);
    }

    private static ResourceHandler<ItemResource> handler(GameTestHelper helper, Direction side) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(PLANT), side);
        helper.assertTrue(handler != null, "station offers an item handler on " + side);
        return handler;
    }

    static void stationsOfferAnItemHandler(GameTestHelper helper) {
        for (Block block : List.of(ModBlocks.DRYING_RACK.get(), ModBlocks.ROASTING_PAN.get(), ModBlocks.HAND_GRINDER.get(),
                ModBlocks.POUR_OVER_BREWER.get())) {
            helper.setBlock(PLANT, block);
            for (Direction side : Direction.values()) {
                handler(helper, side);
            }
            helper.assertTrue(handler(helper, null) != null, "and without a side");
        }
        helper.succeed();
    }

    // Catches a station that skips ModBlockEntities.station: every mod block entity type whose entities are stations has the capability
    static void everyStationTypeHasTheItemCapability(GameTestHelper helper) {
        int stations = 0;
        for (var type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
            var key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
            if (!key.getNamespace().equals(CoffeeBarista.MODID)) {
                continue;
            }
            Block block = type.getValidBlocks().iterator().next();
            if (!(type.create(PLANT, block.defaultBlockState()) instanceof StationBlockEntity<?>)) {
                continue;
            }
            stations++;
            helper.setBlock(PLANT, block);
            helper.assertTrue(handler(helper, null) != null, key + " is a station but has no item capability");
        }
        helper.assertTrue(stations >= 4, "found the stations");
        helper.succeed();
    }

    // Nothing changes until the transaction commits, and an aborted one leaves no trace
    static void stationHandlerFollowsTransactions(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        RoastingPanBlockEntity pan = station(helper, ModBlocks.ROASTING_PAN.get(), RoastingPanBlockEntity.class);
        ResourceHandler<ItemResource> handler = handler(helper, Direction.UP);
        ItemResource green = ItemResource.of(GameTestSupport.green(1));
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(green, 20, transaction), 16, "one charge offered");
            helper.assertTrue(pan.isEmpty(), "nothing poured in before the commit");
        }
        helper.assertTrue(pan.isEmpty(), "an aborted transaction pours nothing in");
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(green, 3, transaction), 3, "three offered");
            helper.assertValueEqual(handler.insert(green, 20, transaction), 13, "the rest of the charge in the same transaction");
            helper.assertValueEqual(handler.insert(ItemResource.of(GameTestSupport.fineCherries(1)), 1, transaction), 0, "cherries refused");
            transaction.commit();
        }
        helper.assertValueEqual(pan.beans().getCount(), 16, "a full charge after the commit");
        helper.assertTrue(handler.getResource(1).isEmpty(), "green coffee is not on offer");
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.extract(1, green, 1, transaction), 0, "green coffee can't be taken out");
            helper.assertValueEqual(handler.insert(green, 1, transaction), 0, "a full charge takes no more");
        }

        RoastGameTests.roastUntil(helper, pan, RoastingPanBlock.Contents.BROWNING);
        ItemResource offered = handler.getResource(1);
        helper.assertTrue(offered.is(ModItems.ROASTED_COFFEE.get()), "browning beans are on offer as roasted coffee");
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.extract(1, offered, 5, transaction), 5, "five taken");
        }
        helper.assertValueEqual(pan.beans().getCount(), 16, "an aborted take leaves the charge on the pan");
        helper.assertTrue(pan.output().isEmpty(), "and nothing in the output");
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.extract(1, offered, 5, transaction), 5, "five taken");
            transaction.commit();
        }
        helper.assertTrue(pan.isEmpty(), "taking from the pan takes the whole charge off the heat");
        helper.assertTrue(ItemStack.matches(pan.output(), offered.toStack(11)), "the rest wait in the output as one stack");
        helper.assertValueEqual(handler.getAmountAsInt(1), 11, "and are on offer");

        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(pan.getBlockPos(), pan.getBlockState(), pan.saveWithFullMetadata(registries), registries);
        helper.assertTrue(ItemStack.matches(((RoastingPanBlockEntity) loaded).output(), pan.output()), "the output survives saving");
        helper.succeed();
    }

    // Fresh cherries fill a lot one at a time and stay on until dried; dried lots come off whole into the hopper below
    static void hoppersFillAndEmptyTheRack(GameTestHelper helper) {
        HopperBlockEntity below = hopper(helper, GROUND);
        DryingRackBlockEntity rack = station(helper, ModBlocks.DRYING_RACK.get(), DryingRackBlockEntity.class);
        hopper(helper, ABOVE, GameTestSupport.fineCherries(18));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(
                        rack.lots().stream().mapToInt(lot -> lot.cherries().getCount()).sum(), 18, "cherries on the rack"))
                .thenExecute(() -> {
                    helper.assertValueEqual(rack.lots().size(), 2, "lots on the rack");
                    helper.assertValueEqual(rack.lots().getFirst().cherries().getCount(), 16, "the first lot filled to sixteen");
                    helper.assertTrue(contents(below).isEmpty(), "fresh cherries stay on the rack");
                    DryingGameTests.dryUntilReady(helper, rack);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(below, ModItems.DRIED_CHERRIES.get()), 18, "dried cherries below"))
                .thenExecute(() -> {
                    helper.assertTrue(rack.lots().isEmpty() && rack.output().isEmpty(), "rack emptied");
                    // A stack a lot, or one stack when both lots dried to the very same batch and the hopper merged them
                    helper.assertTrue(contents(below).size() <= 2, "at most one stack a lot");
                    helper.assertTrue(contents(below).stream().allMatch(stack -> stack.has(ModDataComponents.BATCH.get())), "dried cherries carry a batch");
                })
                .thenSucceed();
    }

    // Green coffee pours in until the charge is full; only browned beans come out, all of the charge as one stack
    static void hoppersFillAndEmptyThePan(GameTestHelper helper) {
        HopperBlockEntity below = hopper(helper, GROUND);
        RoastingPanBlockEntity pan = station(helper, ModBlocks.ROASTING_PAN.get(), RoastingPanBlockEntity.class);
        HopperBlockEntity above = hopper(helper, ABOVE, GameTestSupport.green(20));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(pan.beans().getCount(), 16, "a full charge"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(above, ModItems.GREEN_COFFEE.get()), 4, "the rest wait above");
                    helper.assertTrue(contents(below).isEmpty(), "green coffee stays in the pan");
                    RoastGameTests.roastUntil(helper, pan, RoastingPanBlock.Contents.DEVELOPING);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(below, ModItems.ROASTED_COFFEE.get()), 16, "roasted coffee below"))
                .thenWaitUntil(() -> helper.assertValueEqual(pan.beans().getCount(), 4, "the next charge poured in"))
                .thenIdle(20)
                .thenExecute(() -> {
                    List<ItemStack> roasted = contents(below);
                    helper.assertValueEqual(roasted.size(), 1, "the whole charge in one stack");
                    helper.assertValueEqual(roasted.getFirst().get(ModDataComponents.BATCH.get()).roast().orElseThrow().outcome(),
                            RoastOutcome.MEDIUM, "taken off as a medium roast");
                    helper.assertValueEqual(count(below, ModItems.GREEN_COFFEE.get()), 0, "the cold next charge stays in");
                })
                .thenSucceed();
    }

    // Roasted coffee fills the grinder's hopper, never comes back out whole, and the grounds drop into the hopper below
    static void hoppersFillTheGrinderAndCatchTheGrounds(GameTestHelper helper) {
        HopperBlockEntity below = hopper(helper, GROUND);
        HandGrinderBlockEntity grinder = station(helper, ModBlocks.HAND_GRINDER.get(), HandGrinderBlockEntity.class);
        hopper(helper, ABOVE, GameTestSupport.roasted(20));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(grinder.beans().getCount(), 16, "a full load"))
                .thenExecute(() -> {
                    helper.useBlock(PLANT, player);
                    helper.assertValueEqual(grinder.turns(), 1, "turned once");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(grinder.beans().getCount(), 16, "a turned load takes no more");
                    helper.assertTrue(contents(below).isEmpty(), "whole beans stay in the grinder");
                    for (int turn = grinder.turns(); turn < grinder.turnsNeeded(); turn++) {
                        helper.useBlock(PLANT, player);
                    }
                    helper.assertValueEqual(count(below, ModItems.GROUND_COFFEE.get()), 16, "the grounds caught below");
                    helper.assertTrue(GameTestSupport.drops(helper).isEmpty(), "nothing fell out of the drawer");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(grinder.beans().getCount(), 4, "the next load poured in"))
                .thenSucceed();
    }

    // Grounds, water and cups go in from above in the order a player would use them; empty bottles and filled cups come
    // out below, and the grounds never do
    static void hoppersRunTheBrewer(GameTestHelper helper) {
        HopperBlockEntity below = hopper(helper, GROUND);
        PourOverBrewerBlockEntity brewer = station(helper, ModBlocks.POUR_OVER_BREWER.get(), PourOverBrewerBlockEntity.class);
        HopperBlockEntity above = hopper(helper, ABOVE, new ItemStack(Items.PAPER), GameTestSupport.groundCoffee(2), GameTestSupport.waterBottle(),
                GameTestSupport.waterBottle(), new ItemStack(ModItems.COFFEE_CUP.get(), 4));
        int cups = PourOver.cups(2, 2);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(brewer.pours(), 2, "two pours"))
                .thenExecute(() -> {
                    helper.assertTrue(brewer.hasFilter(), "the filter went in first");
                    helper.assertValueEqual(brewer.grounds().getCount(), 2, "two doses");
                    helper.assertValueEqual(count(above, ModItems.COFFEE_CUP.get()), 4, "cups wait while it brews");
                    BrewGameTests.drainThrough(helper, brewer);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(below, ModItems.BREWED_COFFEE.get()), cups, "cups of coffee below"))
                .thenExecute(() -> {
                    helper.assertValueEqual(count(below, Items.GLASS_BOTTLE), 2, "empty bottles below");
                    helper.assertValueEqual(count(below, ModItems.GROUND_COFFEE.get()), 0, "grounds never come out");
                    helper.assertValueEqual(count(above, ModItems.COFFEE_CUP.get()), 4 - cups, "one cup a serving");
                    helper.assertValueEqual(brewer.stage(), PourOverBrewerBlock.Stage.EMPTY, "the last cup cleared the filter");
                    helper.assertTrue(!brewer.hasFilter(), "and used it up");
                    helper.assertValueEqual(count(below, Items.PAPER), 0, "the filter never comes out");
                })
                .thenSucceed();
    }

    // A hopper puts a filter in while the cone is empty, one at a time, and the grounds wait for it
    static void hopperLoadsAFilter(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = station(helper, ModBlocks.POUR_OVER_BREWER.get(), PourOverBrewerBlockEntity.class);
        ResourceHandler<ItemResource> handler = handler(helper, Direction.UP);
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(ItemResource.of(GameTestSupport.groundCoffee(1)), 1, transaction), 0, "no grounds before a filter");
            transaction.commit();
        }
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(ItemResource.of(new ItemStack(Items.PAPER)), 1, transaction), 1, "a filter goes in");
            helper.assertTrue(!brewer.hasFilter(), "nothing loads before the transaction commits");
            transaction.commit();
        }
        helper.assertValueEqual(brewer.stage(), PourOverBrewerBlock.Stage.FILTER, "a filter in the cone");
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(ItemResource.of(new ItemStack(Items.PAPER)), 1, transaction), 0, "one filter at a time");
            helper.assertValueEqual(handler.insert(ItemResource.of(GameTestSupport.groundCoffee(1)), 1, transaction), 1, "grounds now go in");
            transaction.commit();
        }
        helper.assertValueEqual(brewer.grounds().getCount(), 1, "a dose of grounds");
        helper.succeed();
    }

    // With no hopper below, what automation left in a station's output goes to an empty hand first
    static void stationOutputGoesToAnEmptyHand(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        PourOverBrewerBlockEntity brewer = station(helper, ModBlocks.POUR_OVER_BREWER.get(), PourOverBrewerBlockEntity.class);
        ResourceHandler<ItemResource> handler = handler(helper, Direction.UP);
        try (Transaction transaction = Transaction.openRoot()) {
            handler.insert(ItemResource.of(new ItemStack(Items.PAPER)), 1, transaction);
            transaction.commit();
        }
        try (Transaction transaction = Transaction.openRoot()) {
            handler.insert(ItemResource.of(GameTestSupport.groundCoffee(1)), 1, transaction);
            transaction.commit();
        }
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(ItemResource.of(GameTestSupport.waterBottle()), 1, transaction), 1, "water poured");
            transaction.commit();
        }
        helper.assertTrue(brewer.output().is(Items.GLASS_BOTTLE), "the empty bottle waits in the output");
        helper.useBlock(PLANT, helper.makeMockPlayer(GameType.SURVIVAL));
        helper.assertTrue(brewer.output().isEmpty(), "an empty hand took it");
        helper.assertTrue(GameTestSupport.drops(helper).stream().anyMatch(stack -> stack.is(Items.GLASS_BOTTLE)), "the bottle dropped");
        helper.assertValueEqual(brewer.pours(), 1, "the brew carries on");
        helper.succeed();
    }

    // Mature shrubs on farmland at these spots around PLANT, close enough to pollinate each other
    private static final List<BlockPos> FARM = List.of(PLANT, PLANT.offset(2, 0, 0), PLANT.offset(0, 0, 2), PLANT.offset(2, 0, 2));

    private static CoffeePlantBlockEntity maturePlant(GameTestHelper helper, BlockPos pos, GrowthStage stage) {
        helper.setBlock(pos.below(), Blocks.FARMLAND);
        helper.setBlock(pos, ModBlocks.ARABICA_PLANT.get());
        CoffeePlantBlockEntity plant = helper.getBlockEntity(pos, CoffeePlantBlockEntity.class);
        plant.plant().stage = stage;
        return plant;
    }

    // The pollen search reads the block entities of the chunks around rather than every position, and must still find
    // the same shrubs: mature ones in range, not young ones nor ones too far above
    static void pollenReachesMatureNeighbours(GameTestHelper helper) {
        FARM.forEach(pos -> maturePlant(helper, pos, GrowthStage.MATURE));
        maturePlant(helper, PLANT.offset(1, 0, 1), GrowthStage.SEEDLING);
        maturePlant(helper, PLANT.offset(1, 3, 0), GrowthStage.MATURE);
        List<Genetics> donors = EnvironmentSampler.pollenDonors(helper.getLevel(), helper.absolutePos(PLANT));
        helper.assertValueEqual(donors.size(), FARM.size() - 1, "mature neighbours in range");
        helper.succeed();
    }

    private static final int PLANT_STEPS = 2000;
    private static final int STATION_TICKS = 20 * 60 * 5;
    // Generous ceilings, far above what a normal machine measures, so the test only fails on a real regression
    private static final double PLANT_STEP_BUDGET_MICROS = 250;
    private static final double STATION_TICK_BUDGET_MICROS = 25;

    /**
     * Measures what the mod costs the server and logs it: a coffee plant's random tick (and the two searches in it),
     * and a game tick of each station while it works. A farm of 1000 shrubs gets about 15 random ticks a second (3 per
     * section of 4096 blocks each game tick), so the plant figure matters far less than the stations', which run every
     * tick they are loaded.
     */
    static void manyPlantsAndStationsTickQuickly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A small farm, so the pollen search finds partners
        List<CoffeePlantBlockEntity> farm = FARM.stream().map(pos -> maturePlant(helper, pos, GrowthStage.MATURE)).toList();
        BlockPos plantPos = helper.absolutePos(PLANT);
        double plantMicros = time(PLANT_STEPS, () -> {
            farm.forEach(plant -> plant.plant().stage = GrowthStage.MATURE);
            level.getBlockState(plantPos).randomTick(level, plantPos, level.getRandom());
        });
        double sampleMicros = time(PLANT_STEPS, () -> EnvironmentSampler.sample(level, plantPos));
        double pollenMicros = time(PLANT_STEPS, () -> EnvironmentSampler.pollenDonors(level, plantPos));

        // Stations above the farm, each kept busy: a full rack, a charge over a campfire and a brew draining through
        BlockPos rackAt = new BlockPos(0, 6, 0);
        helper.setBlock(rackAt, ModBlocks.DRYING_RACK.get());
        DryingRackBlockEntity rack = helper.getBlockEntity(rackAt, DryingRackBlockEntity.class);
        for (int lot = 0; lot < DryingRackBlockEntity.SLOTS; lot++) {
            rack.add(GameTestSupport.fineCherries(16));
        }
        BlockPos panAt = new BlockPos(2, 6, 2);
        helper.setBlock(panAt.below(), Blocks.CAMPFIRE);
        helper.setBlock(panAt, ModBlocks.ROASTING_PAN.get());
        RoastingPanBlockEntity pan = helper.getBlockEntity(panAt, RoastingPanBlockEntity.class);
        BlockPos brewerAt = new BlockPos(0, 6, 2);
        helper.setBlock(brewerAt, ModBlocks.POUR_OVER_BREWER.get());
        PourOverBrewerBlockEntity brewer = helper.getBlockEntity(brewerAt, PourOverBrewerBlockEntity.class);

        double rackMicros = time(STATION_TICKS, () -> rack.tick(level, rack.getBlockPos()));
        double panMicros = time(STATION_TICKS, () -> {
            if (pan.isEmpty()) {
                pan.add(GameTestSupport.green(16));
            }
            pan.tick(level, pan.getBlockPos());
            if (pan.roast().phase() == RoastPhase.SMOKING) {
                pan.take();
            }
        });
        double brewerMicros = time(STATION_TICKS, () -> {
            if (brewer.stage() == PourOverBrewerBlock.Stage.EMPTY) {
                brewer.addFilter(new ItemStack(Items.PAPER));
                brewer.addGrounds(GameTestSupport.groundCoffee(PourOver.MAX_GROUNDS));
                brewer.pour(PourOver.MAX_POURS);
            }
            brewer.tick(level, brewer.getBlockPos());
            while (brewer.cups() > 0) {
                brewer.serve();
            }
        });
        double stationMicros = Math.max(rackMicros, Math.max(panMicros, brewerMicros));
        CoffeeBarista.LOGGER.info(String.format(Locale.ROOT,
                "Tick cost: plant random tick %.1f us (environment %.1f us, pollen search %.1f us); rack %.2f us, pan %.2f us,"
                        + " brewer %.2f us a game tick. 1000 shrubs and 100 of each busy station come to about %.2f ms of a 50 ms tick",
                plantMicros, sampleMicros, pollenMicros, rackMicros, panMicros, brewerMicros,
                (15 * plantMicros + 100 * (rackMicros + panMicros + brewerMicros)) / 1000));
        helper.assertTrue(plantMicros < PLANT_STEP_BUDGET_MICROS, "a plant step took " + plantMicros + " us");
        helper.assertTrue(stationMicros < STATION_TICK_BUDGET_MICROS, "a station tick took " + stationMicros + " us");
        helper.succeed();
    }

    // Average microseconds a run, after a warm-up of the same length so the JIT has settled
    private static double time(int runs, Runnable run) {
        for (int i = 0; i < runs; i++) {
            run.run();
        }
        long start = System.nanoTime();
        for (int i = 0; i < runs; i++) {
            run.run();
        }
        return (System.nanoTime() - start) / 1000.0 / runs;
    }
}
