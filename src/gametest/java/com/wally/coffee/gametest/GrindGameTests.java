package com.wally.coffee.gametest;

import java.util.List;
import io.netty.buffer.Unpooled;
import com.wally.coffee.grind.HandGrinderBlock;
import com.wally.coffee.grind.HandGrinderBlockEntity;
import com.wally.coffee.batch.CoffeeText;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModCreativeTabs;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.roast.RoastOutcome;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// The hand grinder
final class GrindGameTests {
    private GrindGameTests() {}

    static void addTests() {
        test("grinder_grinds_roasted_coffee", GrindGameTests::grinderGrindsRoastedCoffee);
        test("grinder_takes_only_roasted_whole_beans", GrindGameTests::grinderTakesOnlyRoastedWholeBeans);
        test("grinder_setting_changes_only_when_empty", GrindGameTests::grinderSettingChangesOnlyWhenEmpty);
        test("grinder_survives_saving", GrindGameTests::grinderSurvivesSaving);
        test("breaking_grinder_drops_beans", GrindGameTests::breakingGrinderDropsBeans);
        test("ground_batch_survives_saving", GrindGameTests::groundBatchSurvivesSaving);
        test("ground_tooltip_is_translated", GrindGameTests::groundTooltipIsTranslated);
        test("grinder_recipe_loads", GrindGameTests::grinderRecipeLoads);
        test("creative_tab_samples_work_in_the_stations", GrindGameTests::creativeTabSamplesWorkInTheStations);
    }

    static HandGrinderBlockEntity grinder(GameTestHelper helper) {
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(PLANT, ModBlocks.HAND_GRINDER.get());
        return GameTestSupport.blockEntity(helper, PLANT, HandGrinderBlockEntity.class);
    }

    static BlockState grinderState(GameTestHelper helper) {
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
        helper.assertTrue(recipe.orElseThrow().value().assemble(input, helper.getLevel().registryAccess()).is(ModItems.HAND_GRINDER.get()), "crafts a hand grinder");
        helper.succeed();
    }
}
