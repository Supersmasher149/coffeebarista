package com.wally.coffee.gametest;

import java.util.List;
import java.util.Optional;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.drying.DryingRackBlock;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.grind.HandGrinderBlock;
import com.wally.coffee.grind.HandGrinderBlockEntity;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.roast.RoastingPanBlock;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastOutcome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// Saving and loading: plants, batches on items, fixed legacy data and each station reopened mid-process
final class SaveGameTests {
    private SaveGameTests() {}

    static void addTests() {
        test("synced_config_is_loaded", SaveGameTests::syncedConfigIsLoaded);
        test("plant_survives_saving", SaveGameTests::plantSurvivesSaving);
        test("loads_pre_simulation_module_data", SaveGameTests::loadsPreSimulationModuleData);
        test("batch_survives_saving", SaveGameTests::batchSurvivesSaving);
        test("batch_syncs_to_clients", SaveGameTests::batchSyncsToClients);
        test("loads_fixed_batch_data", SaveGameTests::loadsFixedBatchData);
        test("batch_tooltip_is_translated", SaveGameTests::batchTooltipIsTranslated);
        test("rack_carries_on_after_reopening", SaveGameTests::rackCarriesOnAfterReopening);
        test("pan_carries_on_after_reopening", SaveGameTests::panCarriesOnAfterReopening);
        test("grinder_carries_on_after_reopening", SaveGameTests::grinderCarriesOnAfterReopening);
        test("brewer_carries_on_after_reopening", SaveGameTests::brewerCarriesOnAfterReopening);
        test("ready_brewer_serves_after_reopening", SaveGameTests::readyBrewerServesAfterReopening);
    }

    // The gameplay options are a SYNCED config (per world, synced), loaded with the world and read from its spec
    private static void syncedConfigIsLoaded(GameTestHelper helper) {
        helper.assertTrue(com.wally.coffee.Config.TYPE == net.neoforged.fml.config.ModConfig.Type.SYNCED, "config is a synced config");
        helper.assertTrue(com.wally.coffee.Config.SPEC.isLoaded(), "synced config spec is loaded with the world");
        helper.assertTrue(com.wally.coffee.Config.GROWTH_SPEED.getAsDouble() == 1.0, "growth speed defaults to 1");
        helper.assertTrue(com.wally.coffee.Config.DISEASE_ENABLED.getAsBoolean(), "disease defaults to on");
        helper.succeed();
    }

    private static void plantSurvivesSaving(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = ripePlant(helper);
        entity.plant().hydration = 33;
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), entity.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof CoffeePlantBlockEntity, "reloads as a coffee plant");
        CoffeePlantBlockEntity copy = (CoffeePlantBlockEntity) loaded;
        helper.assertValueEqual(copy.genetics(), STOCK, "saved genetics");
        helper.assertValueEqual(copy.plant().stage, GrowthStage.RIPE, "saved stage");
        helper.assertValueEqual(copy.plant().hydration, 33.0, "saved hydration");
        helper.succeed();
    }

    private static void loadsPreSimulationModuleData(GameTestHelper helper) {
        // Fixed values encoded by the pre-extraction codecs, including an in-flight fruit cycle.
        CompoundTag fixture;
        try {
            fixture = TagParser.parseCompoundFully("""
                    {
                      block_state: {id: "coffeebarista:arabica_plant", properties: {stage: "green", condition: "diseased"}},
                      block_entity: {
                        id: "coffeebarista:coffee_plant",
                        genetics: {species: "arabica", vigor: 9, yield: 8, quality: 7, drought_tolerance: 6,
                                   temperature_tolerance: 5, disease_resistance: 4, generation: 2},
                        plant: {stage: "green", progress: 2.5d, hydration: 33.0d, nutrients: 61.0d, stress: 17.0d,
                                health: 93.0d, diseased: 1b, pollination: 0.85d, quality_sum: 180.0d, fit_sum: 2.4d, samples: 3,
                                pollen: {species: "arabica", vigor: 5, yield: 5, quality: 7, drought_tolerance: 4,
                                         temperature_tolerance: 4, disease_resistance: 4, generation: 0}}
                      },
                      cherries: {id: "coffeebarista:arabica_cherries", count: 3, components: {"coffeebarista:fruit_quality": "fine"}}
                    }
                    """);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Invalid legacy coffee test data", e);
        }

        var registries = helper.getLevel().registryAccess();
        BlockState state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), fixture.getCompoundOrEmpty("block_state"));
        helper.assertValueEqual(state.getValue(CoffeePlantBlock.STAGE), CoffeePlantBlock.Stage.GREEN, "legacy visible stage");
        helper.assertValueEqual(state.getValue(CoffeePlantBlock.CONDITION), CoffeePlantBlock.Condition.DISEASED, "legacy visible condition");

        CompoundTag original = fixture.getCompoundOrEmpty("block_entity");
        BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(PLANT), state, original, registries);
        helper.assertTrue(loaded instanceof CoffeePlantBlockEntity, "legacy coffee plant loads");
        CoffeePlantBlockEntity entity = (CoffeePlantBlockEntity) loaded;
        helper.assertValueEqual(entity.genetics(), STOCK, "legacy plant genetics");
        helper.assertValueEqual(entity.plant().stage, GrowthStage.GREEN, "legacy plant stage");
        helper.assertValueEqual(entity.plant().pollen.orElseThrow(), Genetics.defaults(Species.ARABICA), "legacy pollen");
        CompoundTag saved = entity.saveWithFullMetadata(registries);
        helper.assertValueEqual(saved.getCompoundOrEmpty("plant"), original.getCompoundOrEmpty("plant"), "legacy fruit cycle data");
        helper.assertValueEqual(saved.getCompoundOrEmpty("genetics"), original.getCompoundOrEmpty("genetics"), "legacy genetics data");

        CompoundTag cherriesData = fixture.getCompoundOrEmpty("cherries");
        cherriesData.getCompoundOrEmpty("components").put("coffeebarista:genetics", original.getCompoundOrEmpty("genetics"));
        ItemStack cherries = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), cherriesData).getOrThrow();
        helper.assertValueEqual(cherries.get(ModDataComponents.GENETICS.get()), STOCK, "legacy cherry genetics");
        helper.assertValueEqual(cherries.get(ModDataComponents.FRUIT_QUALITY.get()), FruitGrade.FINE, "legacy cherry grade");
        helper.succeed();
    }

    private static void batchSurvivesSaving(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, greenCoffee(BATCH)).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(loaded.is(ModItems.GREEN_COFFEE.get()) && loaded.getCount() == 5, "reloads as five green coffee");
        helper.assertValueEqual(loaded.get(ModDataComponents.BATCH.get()), BATCH, "saved batch");
        helper.succeed();
    }

    private static void batchSyncsToClients(GameTestHelper helper) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, greenCoffee(BATCH));
            ItemStack received = ItemStack.STREAM_CODEC.decode(buffer);
            helper.assertValueEqual(received.get(ModDataComponents.BATCH.get()), BATCH, "batch received by the client");
            helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static void loadsFixedBatchData(GameTestHelper helper) {
        // The saved format, plus a field a later version might add: unknown fields are skipped, and a missing
        // quality starts from the source grade.
        CompoundTag fixture;
        try {
            fixture = TagParser.parseCompoundFully("""
                    {
                      full: {id: "coffeebarista:green_coffee", count: 5, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, quality: 66.75d, tasting: {notes: "cocoa"}}}},
                      roasted: {id: "coffeebarista:roasted_coffee", count: 5, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, quality: 66.75d,
                              roast: {outcome: "dark", development: 3.1d}}}},
                      ground: {id: "coffeebarista:ground_coffee", count: 5, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, quality: 66.75d,
                              roast: {outcome: "dark", development: 3.1d}, grind: {size: "fine", consistency: 54.0d}}}},
                      brewed: {id: "coffeebarista:brewed_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, quality: 66.75d,
                              roast: {outcome: "dark", development: 3.1d}, grind: {size: "fine", consistency: 54.0d},
                              brew: {dose: 30.0d, water: 500.0d, seconds: 410.0d}}}},
                      no_water: {id: "coffeebarista:brewed_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, roast: {outcome: "dark", development: 3.1d},
                              grind: {size: "fine", consistency: 54.0d}, brew: {dose: 15.0d, water: 0.0d, seconds: 1.0d}}}},
                      burnt: {id: "coffeebarista:roasted_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, quality: 66.75d,
                              roast: {outcome: "defective", defect: "burnt", development: 4.5d}}}},
                      mismatched: {id: "coffeebarista:roasted_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, roast: {outcome: "medium", defect: "burnt", development: 1d}}}},
                      short: {id: "coffeebarista:green_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                             {species: "arabica", source_grade: "specialty", moisture: 60.0d}}},
                      bad: {id: "coffeebarista:green_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                             {species: "arabica", source_grade: "fine", moisture: 140.0d}}}
                    }
                    """);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Invalid coffee batch test data", e);
        }
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack full = ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("full")).getOrThrow();
        helper.assertValueEqual(full.get(ModDataComponents.BATCH.get()), BATCH, "fixed batch");
        ItemStack fresh = ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("short")).getOrThrow();
        helper.assertValueEqual(fresh.get(ModDataComponents.BATCH.get()), CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.SPECIALTY),
                "batch without quality");
        helper.assertTrue(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("bad")).isError(), "moisture over 100% is rejected");
        helper.assertValueEqual(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("roasted")).getOrThrow().get(ModDataComponents.BATCH.get()),
                BATCH.withRoast(new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3.1)), "roasted batch");
        helper.assertValueEqual(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("ground")).getOrThrow().get(ModDataComponents.BATCH.get()),
                BATCH.withRoast(new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3.1)).withGrind(new Grind(GrindSize.FINE, 54)), "ground batch");
        helper.assertValueEqual(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("brewed")).getOrThrow().get(ModDataComponents.BATCH.get()),
                BATCH.withRoast(new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3.1)).withGrind(new Grind(GrindSize.FINE, 54))
                        .withBrew(new Brew(30, 500, 410)), "brewed batch");
        helper.assertTrue(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("no_water")).isError(), "a brew without water is rejected");
        helper.assertValueEqual(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("burnt")).getOrThrow().get(ModDataComponents.BATCH.get()),
                BATCH.withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4.5)), "burnt batch");
        helper.assertTrue(ItemStack.CODEC.parse(ops, fixture.getCompoundOrEmpty("mismatched")).isError(), "a medium roast can't be burnt");
        helper.succeed();
    }

    private static void batchTooltipIsTranslated(GameTestHelper helper) {
        Language language = Language.getInstance();
        for (Component line : CoffeeTooltip.lines(BATCH, false, true)) {
            helper.assertTrue(allTranslated(line, language), "untranslated tooltip line " + line);
        }
        String text = CoffeeTooltip.lines(BATCH, false, true).stream().map(Component::getString).reduce((a, b) -> a + " | " + b).orElseThrow();
        helper.assertValueEqual(text, "Robusta, from Fine grade cherries | Quality: Fine grade (67/100) | Moisture: 11.5%", "tooltip text");
        helper.assertTrue(language.has(ModItems.GREEN_COFFEE.get().getDescriptionId()), "green coffee has a name");
        helper.succeed();
    }

    private static void rackCarriesOnAfterReopening(GameTestHelper helper) {
        DryingRackBlockEntity rack = rack(helper);
        DryingRackBlockEntity twin = new DryingRackBlockEntity(rack.getBlockPos(), rack.getBlockState());
        // Cherries that were dried a little, taken off and put back carry their drying history
        DryingRackBlockEntity earlier = new DryingRackBlockEntity(rack.getBlockPos(), rack.getBlockState());
        earlier.add(fineCherries(5));
        earlier.dry(SUNNY, 3000);
        ItemStack partDried = earlier.take(true).orElseThrow();
        helper.assertTrue(partDried.is(ModItems.DRIED_CHERRIES.get()), "part-dried cherries");
        for (DryingRackBlockEntity r : List.of(rack, twin)) {
            r.add(fineCherries(16));
            r.dry(SUNNY, 6000);
            r.add(partDried.copy());
            r.add(fineCherries(3));
            r.dry(SUNNY, 2400);
        }
        DryingRackBlock.Contents before = shown(helper);
        helper.assertValueEqual(before, DryingRackBlock.Contents.DRYING, "drying when the world closes");

        DryingRackBlockEntity reopened = reopen(helper, rack);
        helper.assertValueEqual(shown(helper), before, "still shows drying");
        helper.assertValueEqual(reopened.lots().size(), 3, "three lots");
        for (int i = 0; i < 3; i++) {
            DryingRackBlockEntity.Lot lot = reopened.lots().get(i);
            DryingRackBlockEntity.Lot same = twin.lots().get(i);
            helper.assertTrue(ItemStack.matches(lot.cherries(), same.cherries()), "lot " + i + " cherries");
            helper.assertValueEqual(lot.state().moisture, same.state().moisture, "lot " + i + " moisture");
            helper.assertValueEqual(lot.state().lowestMoisture, same.state().lowestMoisture, "lot " + i + " lowest moisture");
            helper.assertValueEqual(lot.state().spoilage, same.state().spoilage, "lot " + i + " spoilage");
        }

        for (int i = 0; i < 200 && shown(helper) != DryingRackBlock.Contents.READY; i++) {
            reopened.dry(SUNNY, 1200);
            twin.dry(SUNNY, 1200);
        }
        helper.assertValueEqual(shown(helper), DryingRackBlock.Contents.READY, "dries to ready after reopening");
        for (int i = 0; i < 3; i++) {
            ItemStack off = reopened.take(true).orElseThrow();
            helper.assertTrue(ItemStack.matches(off, twin.take(true).orElseThrow()), "lot " + i + " comes off as if never reopened");
        }
        helper.assertValueEqual(shown(helper), DryingRackBlock.Contents.EMPTY, "shows empty once taken off");

        // The block ticker drives the reopened rack
        reopened.add(fineCherries(1));
        double fresh = reopened.lots().getFirst().state().moisture;
        DryingRackBlockEntity ticking = reopen(helper, reopened);
        helper.runAfterDelay(DryingRackBlockEntity.STEP_TICKS * 3, () -> {
            helper.assertTrue(ticking.lots().getFirst().state().moisture < fresh, "the reopened rack dries on its own");
            helper.succeed();
        });
    }

    private static void panCarriesOnAfterReopening(GameTestHelper helper) {
        RoastingPanBlockEntity pan = pan(helper, Blocks.STONE.defaultBlockState());
        RoastingPanBlockEntity twin = new RoastingPanBlockEntity(pan.getBlockPos(), pan.getBlockState());
        for (RoastingPanBlockEntity p : List.of(pan, twin)) {
            p.add(green(9));
        }
        roastUntil(helper, pan, RoastingPanBlock.Contents.FIRST_CRACK);
        twin.heat(RoastHeat.MEDIUM.level(), pan.roast().ticks);
        helper.assertValueEqual(twin.roast().ticks, pan.roast().ticks, "twin roasted as long");

        RoastingPanBlockEntity reopened = reopen(helper, pan);
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.FIRST_CRACK, "still shows first crack");
        helper.assertTrue(ItemStack.matches(reopened.beans(), twin.beans()), "same beans");
        helper.assertValueEqual(reopened.roast().ticks, twin.roast().ticks, "same roast time");
        helper.assertValueEqual(reopened.roast().beanTemperature, twin.roast().beanTemperature, "same bean temperature");
        helper.assertValueEqual(reopened.roast().firstCrackTick, twin.roast().firstCrackTick, "same first crack");
        helper.assertValueEqual(reopened.preview(), twin.preview(), "same roast so far");

        reopened.heat(RoastHeat.MEDIUM.level(), 60 * 20);
        twin.heat(RoastHeat.MEDIUM.level(), 60 * 20);
        helper.assertValueEqual(reopened.preview(), twin.preview(), "roasts on as if never reopened");
        helper.assertValueEqual(panShows(helper), RoastingPanBlock.Contents.valueOf(twin.roast().phase().name()), "shows the same phase");
        ItemStack off = reopened.take().orElseThrow();
        helper.assertTrue(off.is(ModItems.ROASTED_COFFEE.get()) && ItemStack.matches(off, twin.take().orElseThrow()), "same roasted coffee");

        // Over a campfire, the reopened pan carries on from its block ticker
        helper.setBlock(GROUND, Blocks.CAMPFIRE);
        reopened.add(green(2));
        reopened.heat(RoastHeat.MEDIUM.level(), 20);
        int ticks = reopened.roast().ticks;
        RoastingPanBlockEntity ticking = reopen(helper, reopened);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(ticking.roast().ticks >= ticks + 35, "the reopened pan roasts on its own, " + ticking.roast().ticks + " ticks");
            helper.succeed();
        });
    }

    private static void grinderCarriesOnAfterReopening(GameTestHelper helper) {
        HandGrinderBlockEntity grinder = grinder(helper);
        BlockPos pos = helper.absolutePos(PLANT);
        helper.getLevel().setBlock(pos, grinderState(helper).setValue(HandGrinderBlock.GRIND, HandGrinderBlock.Setting.FINE), Block.UPDATE_ALL);
        grinder.add(roasted(11));
        helper.assertValueEqual(grinder.setting(), GrindSize.FINE, "set to fine");
        int needed = grinder.turnsNeeded();
        for (int i = 0; i < needed / 2; i++) {
            grinder.crank();
        }

        HandGrinderBlockEntity reopened = reopen(helper, grinder);
        helper.assertTrue(grinderState(helper).getValue(HandGrinderBlock.LOADED), "still shows beans");
        helper.assertValueEqual(reopened.setting(), GrindSize.FINE, "still set to fine");
        helper.assertTrue(ItemStack.matches(reopened.beans(), roasted(11)), "same beans");
        helper.assertValueEqual(reopened.turns(), needed / 2, "same turns");
        helper.assertValueEqual(reopened.turnsNeeded(), needed, "needs the same turns");
        Optional<ItemStack> ground = Optional.empty();
        for (int i = needed / 2; i < needed; i++) {
            ground = reopened.crank();
        }
        ItemStack expected = new ItemStack(ModItems.GROUND_COFFEE.get(), 11);
        expected.set(ModDataComponents.BATCH.get(), HandGrinder.grind(ROASTED, GrindSize.FINE));
        helper.assertTrue(ground.isPresent() && ItemStack.matches(ground.get(), expected), "finishes grinding where it left off");
        helper.assertTrue(!grinderState(helper).getValue(HandGrinderBlock.LOADED), "shows empty once ground");
        helper.succeed();
    }

    private static void brewerCarriesOnAfterReopening(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        PourOverBrewerBlockEntity twin = new PourOverBrewerBlockEntity(brewer.getBlockPos(), brewer.getBlockState());
        for (PourOverBrewerBlockEntity b : List.of(brewer, twin)) {
            b.addFilter(new ItemStack(Items.PAPER));
            b.addGrounds(groundCoffee(3));
            b.pour(3);
            b.brew(60);
        }

        PourOverBrewerBlockEntity reopened = reopen(helper, brewer);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.BREWING, "still shows brewing");
        helper.assertTrue(ItemStack.matches(reopened.grounds(), twin.grounds()), "same grounds");
        helper.assertValueEqual(reopened.pours(), 3, "same water");
        helper.assertValueEqual(reopened.seconds(), twin.seconds(), "same drawdown so far");

        // The block ticker drives the reopened brewer
        double seconds = reopened.seconds();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(reopened.seconds() >= seconds + 15 * PourOver.SECONDS_PER_TICK, "the reopened brewer drains on its own");
            drainThrough(helper, reopened);
            drainThrough(helper, twin);
            helper.assertValueEqual(reopened.cups(), twin.cups(), "same cups");
            while (twin.cups() > 0) {
                helper.assertTrue(ItemStack.matches(reopened.serve().orElseThrow(), twin.serve().orElseThrow()), "same coffee as if never reopened");
            }
            helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "shows empty once served");
            helper.succeed();
        });
    }

    private static void readyBrewerServesAfterReopening(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = filteredBrewer(helper);
        brewer.addGrounds(groundCoffee(4));
        brewer.pour(4);
        drainThrough(helper, brewer);
        ItemStack first = brewer.serve().orElseThrow();
        int left = brewer.cups();

        PourOverBrewerBlockEntity reopened = reopen(helper, brewer);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.READY, "still shows a full carafe");
        helper.assertValueEqual(reopened.cups(), left, "same cups left");
        for (int i = 0; i < left; i++) {
            helper.assertTrue(ItemStack.matches(reopened.serve().orElseThrow(), first), "cup " + (i + 2) + " matches the first");
        }
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.EMPTY, "the last cup empties it");

        // A dry filter, and grounds waiting for water, also survive
        reopened.addFilter(new ItemStack(Items.PAPER));
        PourOverBrewerBlockEntity bare = reopen(helper, reopened);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.FILTER, "still shows the filter");
        helper.assertTrue(bare.hasFilter(), "the filter is still in");
        bare.addGrounds(groundCoffee(2));
        PourOverBrewerBlockEntity dry = reopen(helper, bare);
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.GROUNDS, "still shows grounds");
        List<ItemStack> taken = dry.takeDry();
        helper.assertTrue(taken.stream().anyMatch(s -> ItemStack.matches(s, groundCoffee(2))), "dry grounds come back out");
        helper.assertTrue(taken.stream().anyMatch(s -> s.is(Items.PAPER)), "with their filter");
        helper.succeed();
    }
}
