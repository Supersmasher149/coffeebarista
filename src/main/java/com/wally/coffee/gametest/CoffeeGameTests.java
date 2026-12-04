package com.wally.coffee.gametest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.netty.buffer.Unpooled;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.batch.CoffeeBatches;
import com.wally.coffee.block.CoffeePlantBlock;
import com.wally.coffee.block.CoffeePlantBlockEntity;
import com.wally.coffee.item.CoffeeText;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.DeferredRegister;

// In-world checks, run by runGameTestServer or /test in game
public final class CoffeeGameTests {
    private static final BlockPos GROUND = new BlockPos(0, 1, 0);
    private static final BlockPos PLANT = GROUND.above();
    private static final Genetics STOCK = new Genetics(Species.ARABICA, 9, 8, 7, 6, 5, 4, 2);
    private static final CoffeeBatch BATCH = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE).withMoisture(11.5).adjustQuality(-3.25);

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, CoffeeBarista.MODID);
    private static final Map<String, Supplier<Consumer<GameTestHelper>>> TESTS = new LinkedHashMap<>();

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
        test("wild_arabica_provides_starter_beans",
                helper -> wildCoffeeProvidesStarterBeans(helper, Species.ARABICA, ModItems.ARABICA_BEANS.get()));
        test("wild_robusta_provides_starter_beans",
                helper -> wildCoffeeProvidesStarterBeans(helper, Species.ROBUSTA, ModItems.ROBUSTA_BEANS.get()));
    }

    private CoffeeGameTests() {}

    private static void test(String name, Consumer<GameTestHelper> body) {
        TESTS.put(name, FUNCTIONS.register(name, () -> body));
    }

    public static void register(IEventBus modEventBus) {
        FUNCTIONS.register(modEventBus);
        modEventBus.addListener(CoffeeGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf());
        TESTS.keySet().forEach(name -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true))));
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

    private static List<ItemStack> drops(GameTestHelper helper) {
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
                             {species: "robusta", source_grade: "fine", moisture: 11.5d, quality: 66.75d, roast: {level: "medium"}}}},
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
        for (Component line : CoffeeText.batch(BATCH)) {
            helper.assertTrue(allTranslated(line, language), "untranslated tooltip line " + line);
        }
        String text = CoffeeText.batch(BATCH).stream().map(Component::getString).reduce((a, b) -> a + " | " + b).orElseThrow();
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
}
