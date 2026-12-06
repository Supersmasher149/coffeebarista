package com.wally.coffee.gametest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.netty.buffer.Unpooled;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.batch.CoffeeBatches;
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
import com.wally.coffee.drink.BrewedCoffeeItem;
import com.wally.coffee.batch.CoffeeText;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModCreativeTabs;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTags;
import com.wally.coffee.registry.ModTriggers;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.drink.Dose;
import com.wally.coffee.sim.drink.Drink;
import com.wally.coffee.sim.drink.Drinking;
import com.wally.coffee.sim.drink.Feeling;
import com.wally.coffee.sim.drink.Verdict;
import com.wally.coffee.sim.drying.DryingConditions;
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
import com.wally.coffee.sim.roast.RoastSimulator;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.DeferredRegister;

// In-world checks, run by runGameTestServer or /test in game
public final class CoffeeGameTests {
    static final BlockPos GROUND = new BlockPos(0, 1, 0);
    static final BlockPos PLANT = GROUND.above();
    private static final Genetics STOCK = new Genetics(Species.ARABICA, 9, 8, 7, 6, 5, 4, 2);
    private static final CoffeeBatch BATCH = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE).withMoisture(11.5).adjustQuality(-3.25);

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, CoffeeBarista.MODID);
    private static final Map<String, Integer> TIMEOUTS = new LinkedHashMap<>();
    private static final int TIMEOUT = 100;

    // Tests that change the world around them too much to run beside others: the film scenes clear a wide area and set
    // the weather
    private static final java.util.Set<String> ALONE = java.util.Set.of("film_functions_build_their_scenes");

    static {
        test("planting_keeps_genetics", CoffeeGameTests::plantingKeepsGenetics);
        test("plant_survives_saving", CoffeeGameTests::plantSurvivesSaving);
        test("loads_pre_simulation_module_data", CoffeeGameTests::loadsPreSimulationModuleData);
        test("random_ticks_grow_the_plant", CoffeeGameTests::randomTicksGrowThePlant);
        test("harvest_returns_to_mature", CoffeeGameTests::harvestReturnsToMature);
        test("loupe_does_not_harvest", CoffeeGameTests::loupeDoesNotHarvest);
        test("breaking_drops_bean_with_genetics", CoffeeGameTests::breakingDropsBeanWithGenetics);
        test("pulping_keeps_genetics", CoffeeGameTests::pulpingKeepsGenetics);
        test("batch_survives_saving", CoffeeGameTests::batchSurvivesSaving);
        test("batch_syncs_to_clients", CoffeeGameTests::batchSyncsToClients);
        test("loads_fixed_batch_data", CoffeeGameTests::loadsFixedBatchData);
        test("cherries_start_a_batch", CoffeeGameTests::cherriesStartABatch);
        test("planting_stock_stays_apart_from_green_coffee", CoffeeGameTests::plantingStockStaysApartFromGreenCoffee);
        test("batch_tooltip_is_translated", CoffeeGameTests::batchTooltipIsTranslated);
        test("rack_takes_cherries_and_returns_untouched_ones", CoffeeGameTests::rackReturnsUntouchedCherries);
        test("rack_dries_cherries_into_a_batch", CoffeeGameTests::rackDriesCherries);
        test("rack_ticks_on_its_own", CoffeeGameTests::rackTicks);
        test("rack_survives_saving", CoffeeGameTests::rackSurvivesSaving);
        test("breaking_rack_drops_cherries", CoffeeGameTests::breakingRackDropsCherries);
        test("hulling_makes_green_coffee", CoffeeGameTests::hullingMakesGreenCoffee);
        test("rack_recipe_loads", CoffeeGameTests::rackRecipeLoads);
        test("pan_takes_one_charge_of_green_coffee", CoffeeGameTests::panTakesOneCharge);
        test("pan_heat_comes_from_below", CoffeeGameTests::panHeatComesFromBelow);
        test("pan_roasts_green_coffee", CoffeeGameTests::panRoastsGreenCoffee);
        test("pan_ticks_over_a_campfire", CoffeeGameTests::panTicksOverACampfire);
        test("pan_survives_saving", CoffeeGameTests::panSurvivesSaving);
        test("breaking_pan_drops_beans", CoffeeGameTests::breakingPanDropsBeans);
        test("loupe_does_not_empty_the_pan", CoffeeGameTests::loupeDoesNotEmptyThePan);
        test("loupe_does_not_take_from_the_rack", CoffeeGameTests::loupeDoesNotTakeFromTheRack);
        test("roasted_batch_survives_saving", CoffeeGameTests::roastedBatchSurvivesSaving);
        test("roasted_tooltip_is_translated", CoffeeGameTests::roastedTooltipIsTranslated);
        test("pan_recipe_loads", CoffeeGameTests::panRecipeLoads);
        test("grinder_grinds_roasted_coffee", CoffeeGameTests::grinderGrindsRoastedCoffee);
        test("grinder_takes_only_roasted_whole_beans", CoffeeGameTests::grinderTakesOnlyRoastedWholeBeans);
        test("grinder_setting_changes_only_when_empty", CoffeeGameTests::grinderSettingChangesOnlyWhenEmpty);
        test("grinder_survives_saving", CoffeeGameTests::grinderSurvivesSaving);
        test("breaking_grinder_drops_beans", CoffeeGameTests::breakingGrinderDropsBeans);
        test("ground_batch_survives_saving", CoffeeGameTests::groundBatchSurvivesSaving);
        test("ground_tooltip_is_translated", CoffeeGameTests::groundTooltipIsTranslated);
        test("grinder_recipe_loads", CoffeeGameTests::grinderRecipeLoads);
        test("creative_tab_samples_work_in_the_stations", CoffeeGameTests::creativeTabSamplesWorkInTheStations);
        test("brewer_brews_an_ordinary_cup", CoffeeGameTests::brewerBrewsAnOrdinaryCup);
        test("brewer_takes_each_step_in_order", CoffeeGameTests::brewerTakesEachStepInOrder);
        test("brewer_refuses_grounds_without_a_filter", CoffeeGameTests::brewerRefusesGroundsWithoutAFilter);
        test("brewer_brews_with_a_filter_loaded_first", CoffeeGameTests::brewerBrewsWithAFilterLoadedFirst);
        test("empty_hand_takes_back_a_dry_filter_and_grounds", CoffeeGameTests::emptyHandTakesBackADryFilterAndGrounds);
        test("wet_filter_is_used_up_with_the_last_cup", CoffeeGameTests::wetFilterIsUsedUpWithTheLastCup);
        test("brewer_saved_before_filters_still_loads", CoffeeGameTests::brewerSavedBeforeFiltersStillLoads);
        test("brewer_ticks_on_its_own", CoffeeGameTests::brewerTicks);
        test("brewer_survives_saving", CoffeeGameTests::brewerSurvivesSaving);
        test("breaking_brewer_drops_dry_grounds", CoffeeGameTests::breakingBrewerDropsDryGrounds);
        test("brewed_batch_survives_saving", CoffeeGameTests::brewedBatchSurvivesSaving);
        test("brewed_tooltip_is_translated", CoffeeGameTests::brewedTooltipIsTranslated);
        test("brewer_and_cup_recipes_load", CoffeeGameTests::brewerAndCupRecipesLoad);
        test("rack_carries_on_after_reopening", CoffeeGameTests::rackCarriesOnAfterReopening);
        test("pan_carries_on_after_reopening", CoffeeGameTests::panCarriesOnAfterReopening);
        test("grinder_carries_on_after_reopening", CoffeeGameTests::grinderCarriesOnAfterReopening);
        test("brewer_carries_on_after_reopening", CoffeeGameTests::brewerCarriesOnAfterReopening);
        test("ready_brewer_serves_after_reopening", CoffeeGameTests::readyBrewerServesAfterReopening);
        test("drinking_coffee_lifts_and_returns_the_cup", CoffeeGameTests::drinkingCoffeeLiftsAndReturnsTheCup);
        test("bad_coffee_gives_a_mild_penalty", CoffeeGameTests::badCoffeeGivesAMildPenalty);
        test("coffee_without_extraction_is_drinkable", CoffeeGameTests::coffeeWithoutExtractionIsDrinkable);
        test("tutorial_advancements_load", CoffeeGameTests::tutorialAdvancementsLoad);
        test("stations_award_tutorial_advancements", CoffeeGameTests::stationsAwardTutorialAdvancements);
        test("recipe_book_unlocks_every_recipe", CoffeeGameTests::recipeBookUnlocksEveryRecipe);
        test("wild_arabica_provides_starter_beans",
                helper -> wildCoffeeProvidesStarterBeans(helper, Species.ARABICA, ModItems.ARABICA_BEANS.get()));
        test("wild_robusta_provides_starter_beans",
                helper -> wildCoffeeProvidesStarterBeans(helper, Species.ROBUSTA, ModItems.ROBUSTA_BEANS.get()));
        test("stations_offer_an_item_handler", AutomationGameTests::stationsOfferAnItemHandler);
        test("station_handler_follows_transactions", AutomationGameTests::stationHandlerFollowsTransactions);
        test("hoppers_fill_and_empty_the_rack", 600, AutomationGameTests::hoppersFillAndEmptyTheRack);
        test("hoppers_fill_and_empty_the_pan", 600, AutomationGameTests::hoppersFillAndEmptyThePan);
        test("hoppers_fill_the_grinder_and_catch_the_grounds", 600, AutomationGameTests::hoppersFillTheGrinderAndCatchTheGrounds);
        test("hoppers_run_the_brewer", 600, AutomationGameTests::hoppersRunTheBrewer);
        test("hopper_loads_a_filter", AutomationGameTests::hopperLoadsAFilter);
        test("station_output_goes_to_an_empty_hand", AutomationGameTests::stationOutputGoesToAnEmptyHand);
        test("pollen_reaches_mature_neighbours", AutomationGameTests::pollenReachesMatureNeighbours);
        test("many_plants_and_stations_tick_quickly", AutomationGameTests::manyPlantsAndStationsTickQuickly);
        test("film_functions_build_their_scenes", FilmGameTests::filmFunctionsBuildTheirScenes);
    }

    private CoffeeGameTests() {}

    private static void test(String name, Consumer<GameTestHelper> body) {
        test(name, TIMEOUT, body);
    }

    // A test that needs longer than the usual 100 ticks, such as one waiting on hoppers
    private static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> body);
        TIMEOUTS.put(name, maxTicks);
    }

    public static void register(IEventBus modEventBus) {
        FUNCTIONS.register(modEventBus);
        modEventBus.addListener(CoffeeGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf());
        // Each environment is a batch of its own, run after the others rather than beside them
        var alone = event.registerEnvironment(id("alone"), new TestEnvironmentDefinition.AllOf());
        TIMEOUTS.forEach((name, maxTicks) -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(ALONE.contains(name) ? alone : environment, Identifier.withDefaultNamespace("empty"), maxTicks, 0, true))));
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, name);
    }

    private static CoffeePlantBlockEntity plant(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.DIRT);
        helper.setBlock(PLANT, ModBlocks.ARABICA_PLANT.get());
        return helper.getBlockEntity(PLANT, CoffeePlantBlockEntity.class);
    }

    private static CoffeePlantBlockEntity ripePlant(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = plant(helper);
        entity.setGenetics(STOCK);
        entity.plant().stage = GrowthStage.RIPE;
        entity.plant().pollination = 1;
        CoffeePlantBlock.update(helper.getLevel(), helper.absolutePos(PLANT), entity);
        return entity;
    }

    static List<ItemStack> drops(GameTestHelper helper) {
        AABB around = new AABB(helper.absolutePos(PLANT)).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).stream().map(ItemEntity::getItem).toList();
    }

    private static void plantingKeepsGenetics(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.DIRT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack beans = new ItemStack(ModItems.ARABICA_BEANS.get());
        beans.set(ModDataComponents.GENETICS.get(), STOCK);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, beans);
        helper.placeAt(player, beans, GROUND, Direction.UP);
        helper.assertValueEqual(helper.getBlockEntity(PLANT, CoffeePlantBlockEntity.class).genetics(), STOCK, "planted genetics");
        helper.assertValueEqual(new ItemStack(ModItems.ARABICA_BEANS.get()).get(ModDataComponents.GENETICS.get()),
                Genetics.defaults(Species.ARABICA), "genetics of fresh beans");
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

    private static void randomTicksGrowThePlant(GameTestHelper helper) {
        plant(helper);
        BlockPos absolute = helper.absolutePos(PLANT);
        for (int i = 0; i < 100; i++) {
            BlockState state = helper.getLevel().getBlockState(absolute);
            state.randomTick(helper.getLevel(), absolute, helper.getLevel().getRandom());
        }
        BlockState grown = helper.getLevel().getBlockState(absolute);
        helper.assertTrue(grown.getValue(CoffeePlantBlock.STAGE) != CoffeePlantBlock.Stage.SEED, "left the seed stage");
        helper.succeed();
    }

    private static void harvestReturnsToMature(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = ripePlant(helper);
        helper.useBlock(PLANT, helper.makeMockPlayer(GameType.SURVIVAL));
        helper.assertValueEqual(entity.plant().stage, GrowthStage.MATURE, "stage after picking");
        ItemStack cherries = drops(helper).stream().filter(s -> s.is(ModItems.ARABICA_CHERRIES.get())).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(!cherries.isEmpty(), "cherries dropped");
        helper.assertTrue(cherries.has(ModDataComponents.GENETICS.get()), "cherries carry genetics");
        helper.assertTrue(cherries.has(ModDataComponents.FRUIT_QUALITY.get()), "cherries carry a grade");
        helper.succeed();
    }

    private static void loupeDoesNotHarvest(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = ripePlant(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(entity.plant().stage, GrowthStage.RIPE, "stage after inspecting");
        helper.succeed();
    }

    private static void breakingDropsBeanWithGenetics(GameTestHelper helper) {
        ripePlant(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.ARABICA_BEANS.get())
                && STOCK.equals(s.get(ModDataComponents.GENETICS.get()))), "dropped a bean with the plant's genetics");
        helper.succeed();
    }

    private static void pulpingKeepsGenetics(GameTestHelper helper) {
        ItemStack cherry = new ItemStack(ModItems.ARABICA_CHERRIES.get());
        cherry.set(ModDataComponents.GENETICS.get(), STOCK);
        cherry.set(ModDataComponents.FRUIT_QUALITY.get(), FruitGrade.FINE);
        CraftingInput input = CraftingInput.of(2, 1, List.of(cherry, new ItemStack(Items.WATER_BUCKET)));
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "pulping recipe loaded");
        ItemStack beans = recipe.orElseThrow().value().assemble(input);
        helper.assertTrue(beans.is(ModItems.ARABICA_BEANS.get()) && beans.getCount() == 2, "makes two beans");
        helper.assertValueEqual(beans.get(ModDataComponents.GENETICS.get()), STOCK, "bean genetics");
        helper.succeed();
    }

    private static ItemStack greenCoffee(CoffeeBatch batch) {
        ItemStack stack = new ItemStack(ModItems.GREEN_COFFEE.get(), 5);
        stack.set(ModDataComponents.BATCH.get(), batch);
        return stack;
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

    private static void cherriesStartABatch(GameTestHelper helper) {
        ripePlant(helper);
        helper.useBlock(PLANT, helper.makeMockPlayer(GameType.SURVIVAL));
        ItemStack cherries = drops(helper).stream().filter(s -> s.is(ModItems.ARABICA_CHERRIES.get())).findFirst().orElseThrow();
        helper.assertTrue(!cherries.has(ModDataComponents.BATCH.get()), "picked cherries carry no batch until processed");
        CoffeeBatch batch = CoffeeBatches.fromCherries(cherries).orElseThrow();
        helper.assertValueEqual(batch, CoffeeBatch.fromCherries(Species.ARABICA, cherries.get(ModDataComponents.FRUIT_QUALITY.get())),
                "batch from picked cherries");

        helper.assertValueEqual(CoffeeBatches.fromCherries(new ItemStack(ModItems.ROBUSTA_CHERRIES.get())).orElseThrow(),
                CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.STANDARD), "ungraded cherries count as standard");
        helper.assertTrue(CoffeeBatches.fromCherries(new ItemStack(ModItems.ARABICA_BEANS.get())).isEmpty(), "beans are not cherries");
        helper.succeed();
    }

    private static void plantingStockStaysApartFromGreenCoffee(GameTestHelper helper) {
        helper.assertTrue(!(ModItems.GREEN_COFFEE.get() instanceof BlockItem), "green coffee is not plantable");
        helper.assertTrue(!new ItemStack(ModItems.ARABICA_BEANS.get()).has(ModDataComponents.BATCH.get()), "fresh beans carry no batch");

        ItemStack cherry = new ItemStack(ModItems.ARABICA_CHERRIES.get());
        cherry.set(ModDataComponents.GENETICS.get(), STOCK);
        cherry.set(ModDataComponents.FRUIT_QUALITY.get(), FruitGrade.FINE);
        CraftingInput input = CraftingInput.of(2, 1, List.of(cherry, new ItemStack(Items.WATER_BUCKET)));
        ItemStack beans = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .orElseThrow().value().assemble(input);
        helper.assertTrue(!beans.has(ModDataComponents.BATCH.get()), "pulped beans carry no batch");

        helper.setBlock(GROUND, Blocks.DIRT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack green = greenCoffee(BATCH);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, green);
        helper.placeAt(player, green, GROUND, Direction.UP);
        helper.assertBlockNotPresent(ModBlocks.ARABICA_PLANT.get(), PLANT);
        helper.assertBlockNotPresent(ModBlocks.ROBUSTA_PLANT.get(), PLANT);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 5, "green coffee kept");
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

    private static boolean allTranslated(Component component, Language language) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            if (!language.has(translatable.getKey())) {
                return false;
            }
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component argument && !allTranslated(argument, language)) {
                    return false;
                }
            }
        }
        return component.getSiblings().stream().allMatch(sibling -> allTranslated(sibling, language));
    }

    static final DryingConditions SUNNY = new DryingConditions(0.8F, 0.4F, true, false, false);

    private static DryingRackBlockEntity rack(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(PLANT, ModBlocks.DRYING_RACK.get());
        return helper.getBlockEntity(PLANT, DryingRackBlockEntity.class);
    }

    static ItemStack fineCherries(int count) {
        ItemStack cherries = new ItemStack(ModItems.ARABICA_CHERRIES.get(), count);
        cherries.set(ModDataComponents.GENETICS.get(), STOCK);
        cherries.set(ModDataComponents.FRUIT_QUALITY.get(), FruitGrade.FINE);
        return cherries;
    }

    private static DryingRackBlock.Contents shown(GameTestHelper helper) {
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
        ItemStack green = recipes.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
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
        helper.assertTrue(recipe.orElseThrow().value().assemble(input).is(ModItems.DRYING_RACK.get()), "crafts a drying rack");
        helper.succeed();
    }

    private static final CoffeeBatch GREEN = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11);

    private static RoastingPanBlockEntity pan(GameTestHelper helper, BlockState below) {
        helper.setBlock(GROUND, below);
        helper.setBlock(PLANT, ModBlocks.ROASTING_PAN.get());
        return helper.getBlockEntity(PLANT, RoastingPanBlockEntity.class);
    }

    static ItemStack green(int count) {
        ItemStack stack = new ItemStack(ModItems.GREEN_COFFEE.get(), count);
        stack.set(ModDataComponents.BATCH.get(), GREEN);
        return stack;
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

    private static final CoffeeBatch ROASTED = BATCH.withMoisture(1.6).withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42));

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
        helper.assertTrue(recipe.orElseThrow().value().assemble(input).is(ModItems.ROASTING_PAN.get()), "crafts a roasting pan");
        helper.succeed();
    }

    private static HandGrinderBlockEntity grinder(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(PLANT, ModBlocks.HAND_GRINDER.get());
        return helper.getBlockEntity(PLANT, HandGrinderBlockEntity.class);
    }

    static ItemStack roasted(int count) {
        ItemStack stack = new ItemStack(ModItems.ROASTED_COFFEE.get(), count);
        stack.set(ModDataComponents.BATCH.get(), ROASTED);
        return stack;
    }

    private static BlockState grinderState(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(PLANT));
    }

    private static void grinderGrindsRoastedCoffee(GameTestHelper helper) {
        HandGrinderBlockEntity grinder = grinder(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, roasted(20));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "one load of sixteen taken");
        helper.assertTrue(grinderState(helper).getValue(HandGrinderBlock.LOADED), "grinder shows beans");
        // Holding use repeats it: more of the same beans on a full grinder neither adds them nor turns the crank
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "a full grinder takes no more");
        helper.assertValueEqual(grinder.turns(), 0, "roasted coffee in hand doesn't turn the crank");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(grinder.turns(), 0, "another item doesn't turn the crank");

        int needed = HandGrinder.turns(ROASTED, GrindSize.MEDIUM);
        helper.assertValueEqual(grinder.turnsNeeded(), needed, "turns for a medium-roast load at medium");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (int i = 1; i < needed; i++) {
            helper.useBlock(PLANT, player);
        }
        helper.assertValueEqual(grinder.turns(), needed - 1, "turns counted");
        helper.assertTrue(drops(helper).isEmpty(), "nothing out before the last turn");
        helper.useBlock(PLANT, player);
        helper.assertTrue(grinder.isEmpty(), "grinder emptied");
        helper.assertTrue(!grinderState(helper).getValue(HandGrinderBlock.LOADED), "grinder shows empty");
        ItemStack ground = drops(helper).stream().filter(s -> s.is(ModItems.GROUND_COFFEE.get())).findFirst().orElseThrow();
        helper.assertValueEqual(ground.getCount(), 16, "ground coffee");
        CoffeeBatch batch = ground.get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(batch, HandGrinder.grind(ROASTED, GrindSize.MEDIUM), "grounds carry the roast and the grind");
        helper.assertValueEqual(batch.grind().orElseThrow().size(), GrindSize.MEDIUM, "ground at the grinder's setting");
        helper.assertValueEqual(batch.quality(), ROASTED.quality(), "grinding keeps the quality");
        helper.succeed();
    }

    // The tab's processed coffee must carry a batch the next station accepts, or creative players get dead items
    private static void creativeTabSamplesWorkInTheStations(GameTestHelper helper) {
        for (RoastOutcome outcome : List.of(RoastOutcome.LIGHT, RoastOutcome.MEDIUM, RoastOutcome.DARK)) {
            CoffeeBatch batch = ModCreativeTabs.roastedSample(outcome).get(ModDataComponents.BATCH.get());
            helper.assertValueEqual(batch.roast().orElseThrow().outcome(), outcome, "the " + outcome.id() + " sample's roast");
        }
        HandGrinderBlockEntity grinder = grinder(helper);
        ItemStack roasted = ModCreativeTabs.roastedSample(RoastOutcome.MEDIUM);
        roasted.setCount(16);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, roasted);
        helper.useBlock(PLANT, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the grinder takes the tab's roasted coffee");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        int needed = grinder.turnsNeeded();
        for (int i = 0; i < needed; i++) {
            helper.useBlock(PLANT, player);
        }
        helper.assertTrue(grinder.isEmpty(), "ground in the turns it asked for");
        ItemStack ground = drops(helper).stream().filter(s -> s.is(ModItems.GROUND_COFFEE.get())).findFirst().orElseThrow();
        helper.assertValueEqual(ground.get(ModDataComponents.BATCH.get()),
                ModCreativeTabs.groundSample().get(ModDataComponents.BATCH.get()),
                "grinding the tab's roasted coffee gives the tab's ground coffee");
        helper.assertTrue(PourOver.brewable(ground.get(ModDataComponents.BATCH.get())), "the tab's ground coffee can brew");
        helper.assertValueEqual(ModCreativeTabs.brewedSample().get(ModDataComponents.BATCH.get()),
                PourOver.brew(ground.get(ModDataComponents.BATCH.get()), 1, 1), "the tab's brewed coffee is one dose, one pour");
        helper.succeed();
    }

    private static void grinderTakesOnlyRoastedWholeBeans(GameTestHelper helper) {
        HandGrinderBlockEntity grinder = grinder(helper);
        helper.assertValueEqual(grinder.add(green(4)), 0, "green coffee can't be ground");
        ItemStack mislabelled = new ItemStack(ModItems.ROASTED_COFFEE.get());
        mislabelled.set(ModDataComponents.BATCH.get(), GREEN);
        helper.assertValueEqual(grinder.add(mislabelled), 0, "roasted coffee without a roast is refused");
        ItemStack ground = new ItemStack(ModItems.GROUND_COFFEE.get());
        ground.set(ModDataComponents.BATCH.get(), HandGrinder.grind(ROASTED, GrindSize.FINE));
        helper.assertValueEqual(grinder.add(ground), 0, "ground coffee can't be ground again");
        helper.assertValueEqual(grinder.add(roasted(5)), 5, "roasted coffee goes in");
        helper.assertValueEqual(grinder.add(roasted(20)), 11, "topped up to one load before turning");
        grinder.take();
        grinder.add(roasted(3));
        grinder.crank();
        helper.assertValueEqual(grinder.add(roasted(3)), 0, "no topping up once the crank has turned");
        ItemStack other = new ItemStack(ModItems.ROASTED_COFFEE.get());
        other.set(ModDataComponents.BATCH.get(), ROASTED.adjustQuality(-20));
        helper.assertValueEqual(grinder.add(other), 0, "other beans wait their turn");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(grinder.turns(), 1, "the loupe doesn't turn the crank");
        helper.succeed();
    }

    private static void grinderSettingChangesOnlyWhenEmpty(GameTestHelper helper) {
        HandGrinderBlockEntity grinder = grinder(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        helper.assertValueEqual(grinderState(helper).getValue(HandGrinderBlock.GRIND), HandGrinderBlock.Setting.MEDIUM, "starts at medium");
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(grinderState(helper).getValue(HandGrinderBlock.GRIND), HandGrinderBlock.Setting.FINE, "sneaking turns the adjuster");
        helper.assertValueEqual(grinder.setting(), GrindSize.FINE, "the grinder reads its setting");

        grinder.add(roasted(6));
        grinder.crank();
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(grinderState(helper).getValue(HandGrinderBlock.GRIND), HandGrinderBlock.Setting.FINE,
                "setting kept while loaded");
        helper.assertTrue(grinder.isEmpty(), "sneaking takes the beans back out");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> ItemStack.matches(s, roasted(6))), "beans came back whole");

        grinder.add(roasted(1));
        int turns = HandGrinder.turns(ROASTED, GrindSize.FINE);
        for (int i = 1; i < turns; i++) {
            helper.assertTrue(grinder.crank().isEmpty(), "still grinding");
        }
        CoffeeBatch fine = grinder.crank().orElseThrow().get(ModDataComponents.BATCH.get());
        helper.assertValueEqual(fine.grind().orElseThrow().size(), GrindSize.FINE, "ground fine");
        helper.assertTrue(turns > HandGrinder.turns(ROASTED, GrindSize.MEDIUM), "fine takes longer");
        helper.succeed();
    }

    private static void grinderSurvivesSaving(GameTestHelper helper) {
        HandGrinderBlockEntity grinder = grinder(helper);
        grinder.add(roasted(7));
        grinder.crank();
        grinder.crank();
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(grinder.getBlockPos(), grinder.getBlockState(), grinder.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof HandGrinderBlockEntity, "reloads as a hand grinder");
        HandGrinderBlockEntity copy = (HandGrinderBlockEntity) loaded;
        helper.assertTrue(ItemStack.matches(copy.beans(), grinder.beans()), "saved beans");
        helper.assertValueEqual(copy.turns(), 2, "saved turns");

        BlockEntity empty = BlockEntity.loadStatic(grinder.getBlockPos(), grinder.getBlockState(),
                new HandGrinderBlockEntity(grinder.getBlockPos(), grinder.getBlockState()).saveWithFullMetadata(registries), registries);
        helper.assertTrue(((HandGrinderBlockEntity) empty).isEmpty(), "an empty grinder reloads empty");
        helper.succeed();
    }

    private static void breakingGrinderDropsBeans(GameTestHelper helper) {
        HandGrinderBlockEntity grinder = grinder(helper);
        grinder.add(roasted(3));
        grinder.crank();
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        helper.assertTrue(drops(helper).stream().anyMatch(s -> ItemStack.matches(s, roasted(3))), "dropped the whole beans");
        helper.assertTrue(drops(helper).stream().anyMatch(s -> s.is(ModItems.HAND_GRINDER.get())), "dropped the grinder");
        helper.succeed();
    }

    private static final CoffeeBatch GROUND_BATCH = HandGrinder.grind(ROASTED, GrindSize.COARSE);

    private static void groundBatchSurvivesSaving(GameTestHelper helper) {
        ItemStack ground = new ItemStack(ModItems.GROUND_COFFEE.get(), 3);
        ground.set(ModDataComponents.BATCH.get(), GROUND_BATCH);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, ground).getOrThrow()).getOrThrow();
        helper.assertValueEqual(loaded.get(ModDataComponents.BATCH.get()), GROUND_BATCH, "saved grind");

        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, ground);
            helper.assertValueEqual(ItemStack.STREAM_CODEC.decode(buffer).get(ModDataComponents.BATCH.get()), GROUND_BATCH, "grind received by the client");
            helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static void groundTooltipIsTranslated(GameTestHelper helper) {
        Language language = Language.getInstance();
        for (Component line : CoffeeTooltip.lines(GROUND_BATCH, false, true)) {
            helper.assertTrue(allTranslated(line, language), "untranslated tooltip line " + line);
        }
        helper.assertValueEqual(CoffeeTooltip.lines(GROUND_BATCH, false, true).get(1).getString(),
                "Coarse grind, " + Math.round(GROUND_BATCH.grind().orElseThrow().consistency()) + "% even", "grind line");
        for (GrindSize size : GrindSize.values()) {
            helper.assertTrue(allTranslated(CoffeeText.grindSize(size), language), "grind size " + size.id());
        }
        helper.assertTrue(language.has(ModItems.GROUND_COFFEE.get().getDescriptionId()), "ground coffee has a name");
        helper.assertTrue(language.has(ModBlocks.HAND_GRINDER.get().getDescriptionId()), "the grinder has a name");
        for (String key : List.of("set", "idle", "progress", "done", "full", "busy", "setting", "empty", "load", "preview")) {
            helper.assertTrue(language.has("coffeebarista.grind." + key), "message " + key);
        }
        helper.succeed();
    }

    private static void grinderRecipeLoads(GameTestHelper helper) {
        ItemStack planks = new ItemStack(Items.OAK_PLANKS);
        CraftingInput input = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
                planks, new ItemStack(Items.IRON_INGOT), planks, planks, planks, planks));
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.orElseThrow().value().assemble(input).is(ModItems.HAND_GRINDER.get()), "crafts a hand grinder");
        helper.succeed();
    }

    private static PourOverBrewerBlockEntity brewer(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(PLANT, ModBlocks.POUR_OVER_BREWER.get());
        return helper.getBlockEntity(PLANT, PourOverBrewerBlockEntity.class);
    }

    // A brewer with a paper filter already in its cone
    private static PourOverBrewerBlockEntity filteredBrewer(GameTestHelper helper) {
        PourOverBrewerBlockEntity brewer = brewer(helper);
        helper.assertTrue(brewer.addFilter(new ItemStack(Items.PAPER)), "a paper filter goes in");
        return brewer;
    }

    static ItemStack groundCoffee(int count) {
        ItemStack stack = new ItemStack(ModItems.GROUND_COFFEE.get(), count);
        stack.set(ModDataComponents.BATCH.get(), GROUND_BATCH);
        return stack;
    }

    static ItemStack waterBottle() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    private static PourOverBrewerBlock.Stage brewerShows(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(PLANT)).getValue(PourOverBrewerBlock.STAGE);
    }

    static void drainThrough(GameTestHelper helper, PourOverBrewerBlockEntity brewer) {
        for (int i = 0; i < 10 * 60 * 20 && brewer.cups() == 0; i++) {
            brewer.brew(1);
        }
        helper.assertValueEqual(brewerShows(helper), PourOverBrewerBlock.Stage.READY, "brewer shows a full carafe");
    }

    static void hold(Player player, ItemStack stack) {
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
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
        ItemStack coffee = player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(ModItems.BREWED_COFFEE.get()))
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
        helper.assertTrue(old.getBooleanOr("filter", false), "a filter is saved");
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

    private static final CoffeeBatch BREWED = PourOver.brew(GROUND_BATCH, 1, 1);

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
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, brewer, helper.getLevel()).orElseThrow().value().assemble(brewer)
                .is(ModItems.POUR_OVER_BREWER.get()), "crafts a brewer");
        ItemStack b = new ItemStack(Items.BRICK);
        CraftingInput cups = CraftingInput.of(3, 2, List.of(b, ItemStack.EMPTY, b, ItemStack.EMPTY, b, ItemStack.EMPTY));
        ItemStack made = recipes.getRecipeFor(RecipeType.CRAFTING, cups, helper.getLevel()).orElseThrow().value().assemble(cups);
        helper.assertTrue(made.is(ModItems.COFFEE_CUP.get()) && made.getCount() == 2, "bricks make two cups");
        helper.succeed();
    }

    // The tutorial, in order: each advancement follows the one before it
    private static final List<String> TUTORIAL = List.of("root", "wild_beans", "planting", "harvest", "drying", "hulling",
            "roasting", "grinding", "brewing", "drinking");

    private static AdvancementHolder advancement(GameTestHelper helper, String name) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(id(name));
        helper.assertTrue(holder != null, "advancement " + name + " loaded");
        return holder;
    }

    private static boolean earned(GameTestHelper helper, ServerPlayer player, String name) {
        return player.getAdvancements().getOrStartProgress(advancement(helper, name)).isDone();
    }

    // The item a player holds at each step, which unlocks the recipe for the next one in the recipe book
    private static Map<String, Item> recipeUnlockedBy() {
        return Map.of(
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

    // Drinks one cup from the stack the way finishing the drink animation does, and returns what is left in the hand
    private static ItemStack drinkOne(Player player, ItemStack stack) {
        return stack.finishUsingItem(player.level(), player);
    }

    // The player has each of the drink's effects at its level, and nothing else
    private static void assertFeels(GameTestHelper helper, Player player, Drink drink) {
        helper.assertValueEqual(player.getActiveEffects().size(), drink.doses().size(), "number of effects");
        for (Dose dose : drink.doses()) {
            MobEffectInstance effect = player.getEffect(BrewedCoffeeItem.effect(dose.feeling()));
            helper.assertTrue(effect != null, "feels " + dose.feeling().id());
            helper.assertValueEqual(effect.getAmplifier(), dose.level() - 1, dose.feeling().id() + " level");
            helper.assertTrue(Math.abs(effect.getDuration() - dose.seconds() * 20) <= 1, dose.feeling().id() + " lasts " + effect.getDuration());
        }
    }

    private static void drinkingCoffeeLiftsAndReturnsTheCup(GameTestHelper helper) {
        ItemStack coffee = ModCreativeTabs.brewedSample().copyWithCount(2);
        helper.assertValueEqual(coffee.getUseAnimation(), ItemUseAnimation.DRINK, "drunk, not eaten");
        Drink drink = Drinking.drink(coffee.get(ModDataComponents.BATCH.get()));
        helper.assertValueEqual(drink.verdict(), Verdict.ORDINARY, "the ordinary cup");

        // A mock player, which drops the extra empty cup that a server player puts in its inventory when more cups are left
        // in the hand; vanilla handles that, as for honey bottles. The last cup turns into the empty cup in the hand.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(20);
        ItemStack left = drinkOne(player, coffee);
        helper.assertTrue(left.is(ModItems.BREWED_COFFEE.get()) && left.getCount() == 1, "one cup drunk from two, got " + left);
        helper.assertTrue(player.hasEffect(MobEffects.SPEED) && player.hasEffect(MobEffects.HASTE), "an ordinary cup lifts");
        assertFeels(helper, player, drink);
        helper.assertTrue(player.getActiveEffects().stream().allMatch(e -> e.getEffect().value().isBeneficial()), "and only lifts");

        ItemStack last = drinkOne(player, left);
        helper.assertTrue(last.is(ModItems.COFFEE_CUP.get()) && last.getCount() == 1, "the last cup leaves the empty cup in the hand, got " + last);

        // Great coffee: a balanced cup of fine beans lifts more and longer
        Player gourmet = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack great = new ItemStack(ModItems.BREWED_COFFEE.get());
        great.set(ModDataComponents.BATCH.get(), ModCreativeTabs.brewedSample().get(ModDataComponents.BATCH.get()).withQuality(75));
        Drink greatDrink = BrewedCoffeeItem.drink(great);
        helper.assertValueEqual(greatDrink.verdict(), Verdict.GREAT, "fine coffee brewed right");
        drinkOne(gourmet, great);
        assertFeels(helper, gourmet, greatDrink);
        helper.assertTrue(gourmet.getEffect(MobEffects.HASTE).getAmplifier() > player.getEffect(MobEffects.HASTE).getAmplifier(), "stronger focus");
        helper.succeed();
    }

    private static void badCoffeeGivesAMildPenalty(GameTestHelper helper) {
        CoffeeBatch balanced = ModCreativeTabs.brewedSample().get(ModDataComponents.BATCH.get());
        Map<Flavour, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> expected = Map.of(
                Flavour.SOUR, MobEffects.HUNGER, Flavour.BITTER, MobEffects.MINING_FATIGUE, Flavour.WEAK, MobEffects.SLOWNESS);
        for (var entry : expected.entrySet()) {
            Extraction measured = balanced.extraction().orElseThrow();
            ItemStack cup = new ItemStack(ModItems.BREWED_COFFEE.get());
            cup.set(ModDataComponents.BATCH.get(), balanced.withExtraction(new Extraction(measured.yield(), measured.strength(), entry.getKey())));
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.assertTrue(drinkOne(player, cup).is(ModItems.COFFEE_CUP.get()), entry.getKey().id() + " cup is still drunk");
            helper.assertTrue(player.hasEffect(entry.getValue()), entry.getKey().id() + " cup's penalty");
            helper.assertTrue(!player.hasEffect(MobEffects.HASTE) && !player.hasEffect(MobEffects.SPEED), entry.getKey().id() + " cup gives no lift");
            MobEffectInstance penalty = player.getEffect(entry.getValue());
            helper.assertTrue(penalty.getAmplifier() == 0 && penalty.getDuration() <= 30 * 20, entry.getKey().id() + " penalty is mild: " + penalty);
        }

        // A defective roast tastes of its defect, however it was brewed
        ItemStack burnt = new ItemStack(ModItems.BREWED_COFFEE.get());
        burnt.set(ModDataComponents.BATCH.get(), PourOver.brew(HandGrinder.grind(BURNT_ROAST, GrindSize.MEDIUM), 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        drinkOne(player, burnt);
        helper.assertTrue(player.hasEffect(MobEffects.HUNGER) && !player.hasEffect(MobEffects.HASTE), "burnt coffee turns the stomach");
        helper.succeed();
    }

    private static final CoffeeBatch BURNT_ROAST = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.SPECIALTY)
            .withMoisture(RoastSimulator.DRY_MOISTURE).withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4));

    private static void coffeeWithoutExtractionIsDrinkable(GameTestHelper helper) {
        // A cup brewed before extraction existed, as an old save loads it
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved;
        try {
            saved = TagParser.parseCompoundFully("""
                    {id: "coffeebarista:brewed_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                        {species: "arabica", source_grade: "standard", moisture: 1.6d, quality: 45.0d,
                         roast: {outcome: "medium", defect: "none", development: 1.8d},
                         grind: {size: "medium", consistency: 76.0d}, brew: {dose: 15.0d, water: 250.0d, seconds: 210.0d}}}}""");
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        ItemStack old = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        CoffeeBatch oldBatch = old.get(ModDataComponents.BATCH.get());
        helper.assertTrue(oldBatch.extraction().isEmpty(), "saved without an extraction");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(drinkOne(player, old).is(ModItems.COFFEE_CUP.get()), "the old cup is drunk");
        assertFeels(helper, player, Drinking.drink(oldBatch));
        helper.assertTrue(player.hasEffect(MobEffects.HASTE), "an old ordinary cup still lifts");

        // A cup with no batch at all, as /give makes it
        Player another = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(drinkOne(another, new ItemStack(ModItems.BREWED_COFFEE.get())).is(ModItems.COFFEE_CUP.get()), "the bare cup is drunk");
        assertFeels(helper, another, Drinking.plain());
        helper.succeed();
    }

    private static void wildCoffeeProvidesStarterBeans(GameTestHelper helper, Species species, Item beans) {
        var level = helper.getLevel();
        var featureKey = ResourceKey.create(Registries.FEATURE, id("wild_" + species.id()));
        var feature = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(featureKey).value();
        var generator = level.getChunkSource().getGenerator();
        BlockPos pos = helper.absolutePos(PLANT);

        helper.setBlock(GROUND, Blocks.SAND);
        helper.assertTrue(!feature.place(level, generator, level.getRandom(), pos), "wild coffee rejects sand");

        helper.setBlock(GROUND, Blocks.GRASS_BLOCK);
        helper.assertTrue(feature.place(level, generator, level.getRandom(), pos), "wild coffee grows on grass blocks");
        CoffeePlantBlockEntity entity = helper.getBlockEntity(PLANT, CoffeePlantBlockEntity.class);
        helper.assertValueEqual(level.getBlockState(pos).getValue(CoffeePlantBlock.STAGE),
                CoffeePlantBlock.Stage.MATURE, "visible wild stage");
        helper.assertValueEqual(entity.plant().stage, GrowthStage.MATURE, "wild growth stage");
        helper.assertValueEqual(entity.genetics().species(), species, "wild species");

        level.destroyBlock(pos, true);
        helper.assertTrue(drops(helper).stream().anyMatch(stack -> stack.is(beans)
                && entity.genetics().equals(stack.get(ModDataComponents.GENETICS.get()))), "wild shrub drops beans with its genetics");
        helper.succeed();
    }

    // What closing and reopening the world does to a block entity: the chunk saves it to its region file, compressed,
    // and on loading creates a new one from that against the block state saved with the chunk. The new one takes the
    // old one's place, ticker included, so whatever the test does next happens to the reopened station.
    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> T reopen(GameTestHelper helper, T entity) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        BlockPos pos = entity.getBlockPos();
        CompoundTag saved = level.getChunkAt(pos).getBlockEntityNbtForSaving(pos, registries);
        helper.assertTrue(saved != null, "the chunk saves the block entity");
        BlockState state = level.getBlockState(pos);
        try {
            ByteArrayOutputStream file = new ByteArrayOutputStream();
            NbtIo.writeCompressed(saved, file);
            saved = NbtIo.readCompressed(new ByteArrayInputStream(file.toByteArray()), NbtAccounter.unlimitedHeap());
            ByteArrayOutputStream palette = new ByteArrayOutputStream();
            NbtIo.writeCompressed(NbtUtils.writeBlockState(state), palette);
            state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                    NbtIo.readCompressed(new ByteArrayInputStream(palette.toByteArray()), NbtAccounter.unlimitedHeap()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.assertValueEqual(state, level.getBlockState(pos), "the block state survives saving");
        BlockEntity loaded = BlockEntity.loadStatic(pos, state, saved, registries);
        helper.assertTrue(loaded != null && loaded.getClass() == entity.getClass(), "reloads as the same station");
        loaded.setLevel(level);
        level.getChunkAt(pos).addAndRegisterBlockEntity(loaded);
        helper.assertTrue(entity.isRemoved() && level.getBlockEntity(pos) == loaded, "the reloaded station replaced the old one");
        // Clients get only the block state: no station sends its contents in chunk data or updates
        helper.assertTrue(loaded.getUpdateTag(registries).isEmpty() && loaded.getUpdatePacket() == null, "nothing more is synced to clients");
        return (T) loaded;
    }

    // Each test runs a station to the middle of its work, reopens it, carries on, and compares the outcome with a twin
    // off the level that went through the same steps without reopening.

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
