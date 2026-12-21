package com.wally.coffee.gametest;

import java.util.ArrayList;
import java.util.List;
import com.wally.coffee.batch.CoffeeBatches;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.plant.PulpingRecipe;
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
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// Coffee plants: planting, growing, harvesting, pulping and wild beans
final class PlantGameTests {
    private PlantGameTests() {}

    static void addTests() {
        test("planting_keeps_genetics", PlantGameTests::plantingKeepsGenetics);
        test("random_ticks_grow_the_plant", PlantGameTests::randomTicksGrowThePlant);
        test("harvest_returns_to_mature", PlantGameTests::harvestReturnsToMature);
        test("loupe_does_not_harvest", PlantGameTests::loupeDoesNotHarvest);
        test("loupe_names_growing_remedies", PlantGameTests::loupeNamesGrowingRemedies);
        test("loupe_names_a_bad_climate", PlantGameTests::loupeNamesABadClimate);
        test("loupe_names_darkness", PlantGameTests::loupeNamesDarkness);
        test("breaking_drops_bean_with_genetics", PlantGameTests::breakingDropsBeanWithGenetics);
        test("pulping_keeps_genetics", PlantGameTests::pulpingKeepsGenetics);
        test("pulping_shift_click_uses_one_bucket", PlantGameTests::pulpingShiftClickUsesOneBucket);
        test("pulping_rejects_ambiguous_ingredients", PlantGameTests::pulpingRejectsAmbiguousIngredients);
        test("cherries_start_a_batch", PlantGameTests::cherriesStartABatch);
        test("planting_stock_stays_apart_from_green_coffee", PlantGameTests::plantingStockStaysApartFromGreenCoffee);
        test("wild_arabica_provides_starter_beans",
                helper -> wildCoffeeProvidesStarterBeans(helper, Species.ARABICA, ModItems.ARABICA_BEANS.get()));
        test("wild_robusta_provides_starter_beans",
                helper -> wildCoffeeProvidesStarterBeans(helper, Species.ROBUSTA, ModItems.ROBUSTA_BEANS.get()));
    }

    static CoffeePlantBlockEntity plant(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.DIRT);
        helper.setBlock(PLANT, ModBlocks.ARABICA_PLANT.get());
        return GameTestSupport.blockEntity(helper, PLANT, CoffeePlantBlockEntity.class);
    }

    static CoffeePlantBlockEntity ripePlant(GameTestHelper helper) {
        CoffeePlantBlockEntity entity = plant(helper);
        entity.setGenetics(STOCK);
        entity.plant().stage = GrowthStage.RIPE;
        entity.plant().pollination = 1;
        CoffeePlantBlock.update(helper.getLevel(), helper.absolutePos(PLANT), entity);
        return entity;
    }

    private static void plantingKeepsGenetics(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.DIRT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack beans = new ItemStack(ModItems.ARABICA_BEANS.get());
        beans.set(ModDataComponents.GENETICS.get(), STOCK);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, beans);
        helper.placeAt(player, beans, GROUND, Direction.UP);
        helper.assertValueEqual(GameTestSupport.blockEntity(helper, PLANT, CoffeePlantBlockEntity.class).genetics(), STOCK, "planted genetics");
        helper.assertValueEqual(new ItemStack(ModItems.ARABICA_BEANS.get()).get(ModDataComponents.GENETICS.get()),
                Genetics.defaults(Species.ARABICA), "genetics of fresh beans");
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

    private static void loupeNamesGrowingRemedies(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.DIRT);
        helper.setBlock(GROUND.east(), Blocks.DIRT);
        helper.setBlock(PLANT, ModBlocks.ROBUSTA_PLANT.get());
        helper.setBlock(PLANT.east(), ModBlocks.ROBUSTA_PLANT.get());
        var plant = GameTestSupport.blockEntity(helper, PLANT, CoffeePlantBlockEntity.class);
        var young = GameTestSupport.blockEntity(helper, PLANT.east(), CoffeePlantBlockEntity.class);
        plant.plant().stage = GrowthStage.RIPE;
        plant.plant().nutrients = 0;
        CoffeePlantBlock.update(helper.getLevel(), helper.absolutePos(PLANT), plant);

        MessagePlayer player = new MessagePlayer(helper);
        hold(player, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        helper.useBlock(PLANT, player);
        var keys = player.takeMessageKeys(helper);
        helper.assertTrue(keys.contains("coffeebarista.loupe.advice.nutrients_ripe"), "ripe plant gets harvest-first advice");
        helper.assertFalse(keys.contains("coffeebarista.loupe.advice.nutrients"), "no advice to fertilise the ripe plant now");
        helper.assertTrue(keys.contains("coffeebarista.loupe.advice.partner"), "young Robusta is not a pollen donor");

        young.plant().stage = GrowthStage.MATURE;
        CoffeePlantBlock.update(helper.getLevel(), helper.absolutePos(PLANT.east()), young);
        helper.useBlock(PLANT, player);
        helper.assertFalse(player.takeMessageKeys(helper).contains("coffeebarista.loupe.advice.partner"), "mature Robusta donates pollen");
        helper.succeed();
    }

    private static final String ADVICE = "coffeebarista.loupe.advice.";

    // The loupe's advice about where the plant stands, without the prefix, if it stood in this biome. The biome is put
    // back at once, so tests running beside this one never see it.
    private static List<String> siteAdvice(GameTestHelper helper, ResourceKey<Biome> biome) {
        var level = helper.getLevel();
        Holder<Biome> before = level.getBiome(helper.absolutePos(PLANT));
        MessagePlayer player = new MessagePlayer(helper);
        hold(player, new ItemStack(ModItems.COFFEE_LOUPE.get()));
        try {
            fillBiome(helper, level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome));
            helper.useBlock(PLANT, player);
        } finally {
            fillBiome(helper, before);
        }
        List<String> site = List.of("too_hot", "too_cold", "too_dark", "scorch");
        return player.takeMessageKeys(helper).stream().filter(key -> key.startsWith(ADVICE))
                .map(key -> key.substring(ADVICE.length())).filter(site::contains).toList();
    }

    // Biomes are stored in 4-block cells and blurred into their neighbours, so the cells around are set too
    private static void fillBiome(GameTestHelper helper, Holder<Biome> biome) {
        // Filling with the biome already there counts as an error
        if (helper.getLevel().getBiome(helper.absolutePos(PLANT)).equals(biome)) {
            return;
        }
        BlockPos from = helper.absolutePos(PLANT).offset(-4, -4, -4);
        BlockPos to = helper.absolutePos(PLANT).offset(4, 4, 4);
        // The fill refuses to touch a chunk that isn't loaded, and the area can reach into one
        BlockPos.betweenClosed(from, to).forEach(helper.getLevel()::getChunkAt);
        FillBiomeCommand.fill(helper.getLevel(), from, to, biome).ifRight(error -> helper.fail(error.getMessage()));
    }

    private static void loupeNamesABadClimate(GameTestHelper helper) {
        ripePlant(helper);
        helper.assertValueEqual(siteAdvice(helper, Biomes.PLAINS), List.of(), "advice in plains");
        // In full sun too, but shade wouldn't be enough, so it isn't suggested
        helper.assertValueEqual(siteAdvice(helper, Biomes.DESERT), List.of("too_hot"), "advice in a desert");
        helper.assertValueEqual(siteAdvice(helper, Biomes.SNOWY_PLAINS), List.of("too_cold"), "advice in snowy plains");
        helper.succeed();
    }

    private static void loupeNamesDarkness(GameTestHelper helper) {
        ripePlant(helper);
        // Walled in up to the block above it, where the light is read, and roofed over
        List<BlockPos> box = new ArrayList<>();
        for (BlockPos inside : List.of(PLANT, PLANT.above())) {
            Direction.Plane.HORIZONTAL.forEach(side -> box.add(inside.relative(side)));
        }
        box.add(PLANT.above(2));
        box.forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        // The light takes a moment to go
        helper.succeedWhen(() -> {
            helper.assertValueEqual(siteAdvice(helper, Biomes.PLAINS), List.of("too_dark"), "advice in the dark");
            box.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        });
    }

    private static void pulpingKeepsGenetics(GameTestHelper helper) {
        ItemStack cherry = fineCherries(1);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        for (List<ItemStack> items : List.of(List.of(cherry, bucket), List.of(bucket, cherry))) {
            CraftingInput input = CraftingInput.of(2, 1, items);
            var recipe = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
            helper.assertTrue(recipe.isPresent(), "pulping recipe loaded");
            ItemStack beans = recipe.orElseThrow().value().assemble(input, helper.getLevel().registryAccess());
            helper.assertTrue(beans.is(ModItems.ARABICA_BEANS.get()) && beans.getCount() == 2, "makes two beans");
            helper.assertValueEqual(beans.get(ModDataComponents.GENETICS.get()), STOCK, "bean genetics");
            var remaining = recipe.orElseThrow().value().getRemainingItems(input);
            helper.assertTrue(remaining.get(items.indexOf(bucket)).is(Items.WATER_BUCKET), "the water bucket is kept in its slot");
            helper.assertTrue(remaining.get(items.indexOf(cherry)).isEmpty(), "nothing is left of the cherry");
        }
        helper.succeed();
    }

    private static void pulpingShiftClickUsesOneBucket(GameTestHelper helper) {
        helper.setBlock(PLANT, Blocks.CRAFTING_TABLE);
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            var access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(PLANT));
            var menu = new CraftingMenu(1, player.getInventory(), access);
            menu.getSlot(1).set(fineCherries(12));
            menu.getSlot(2).set(new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(menu.getSlot(0).hasItem(), "pulping is offered");
            menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
            helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "one shift-click pulps every cherry");
            helper.assertTrue(menu.getSlot(2).getItem().is(Items.WATER_BUCKET), "the full bucket stays in the grid");
            helper.assertValueEqual(player.getInventory().countItem(ModItems.ARABICA_BEANS.get()), 24, "beans crafted into inventory");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void pulpingRejectsAmbiguousIngredients(GameTestHelper helper) {
        var recipe = new PulpingRecipe(CraftingBookCategory.MISC,
                Ingredient.of(ModItems.ARABICA_CHERRIES.get(), Items.WATER_BUCKET), Ingredient.of(Items.WATER_BUCKET),
                new ItemStack(ModItems.ARABICA_BEANS.get(), 2));
        ItemStack cherry = fineCherries(1);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        for (List<ItemStack> items : List.of(List.of(cherry, bucket), List.of(bucket, cherry))) {
            CraftingInput input = CraftingInput.of(2, 1, items);
            helper.assertFalse(recipe.matches(input, helper.getLevel()), "a second input cannot serve as the material");
            helper.assertTrue(recipe.assemble(input, helper.getLevel().registryAccess()).isEmpty(), "ambiguous grid has no output");
        }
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
                .orElseThrow().value().assemble(input, helper.getLevel().registryAccess());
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

    private static void wildCoffeeProvidesStarterBeans(GameTestHelper helper, Species species, Item beans) {
        var level = helper.getLevel();
        var featureKey = ResourceKey.create(Registries.CONFIGURED_FEATURE, id("wild_" + species.id()));
        var feature = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(featureKey).value();
        var generator = level.getChunkSource().getGenerator();
        BlockPos pos = helper.absolutePos(PLANT);

        helper.setBlock(GROUND, Blocks.SAND);
        helper.assertTrue(!feature.place(level, generator, level.getRandom(), pos), "wild coffee rejects sand");

        helper.setBlock(GROUND, Blocks.GRASS_BLOCK);
        helper.assertTrue(feature.place(level, generator, level.getRandom(), pos), "wild coffee grows on grass blocks");
        CoffeePlantBlockEntity entity = GameTestSupport.blockEntity(helper, PLANT, CoffeePlantBlockEntity.class);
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
