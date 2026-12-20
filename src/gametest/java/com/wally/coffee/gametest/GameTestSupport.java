package com.wally.coffee.gametest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import com.mojang.authlib.GameProfile;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastSimulator;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.DrinkGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// Shared fixtures and helpers, and the registration of every test
final class GameTestSupport {
    static final BlockPos GROUND = new BlockPos(0, 1, 0);

    static final BlockPos PLANT = GROUND.above();

    static final Genetics STOCK = new Genetics(Species.ARABICA, 9, 8, 7, 6, 5, 4, 2);

    static final CoffeeBatch BATCH = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE).withMoisture(11.5).adjustQuality(-3.25);

    // 1.21.1 has no code-registered tests, so each test is a TestFunction handed out by a @GameTestGenerator below
    static final Map<String, Consumer<GameTestHelper>> BODIES = new LinkedHashMap<>();

    static final Map<String, Integer> TIMEOUTS = new LinkedHashMap<>();

    static final int TIMEOUT = 100;

    // Tests that change the world around them too much to run beside others: the film scenes clear a wide area and set
    // the weather
    static final java.util.Set<String> ALONE = java.util.Set.of("film_functions_build_their_scenes");

    static void test(String name, Consumer<GameTestHelper> body) {
        test(name, TIMEOUT, body);
    }

    // A test that needs longer than the usual 100 ticks, such as one waiting on hoppers
    static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        BODIES.put(name, body);
        TIMEOUTS.put(name, maxTicks);
    }

    static void register(IEventBus modEventBus) {
        modEventBus.addListener(GameTestSupport::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        event.register(Generator.class);
    }

    // Every test runs in the empty structure (data/coffeebarista/structure/empty.nbt). Each batch is run after the others
    // rather than beside them, so the tests that change the world too much get a batch of their own.
    public static final class Generator {
        @GameTestGenerator
        public static List<TestFunction> tests() {
            List<TestFunction> tests = new java.util.ArrayList<>();
            BODIES.forEach((name, body) -> tests.add(new TestFunction(ALONE.contains(name) ? "alone" : "default", name,
                    id("empty").toString(), Rotation.NONE, TIMEOUTS.get(name), 0, true, body)));
            return tests;
        }
    }

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, name);
    }

    // 26.3's GameTestHelper.getBlockEntity(pos, type)
    static <T extends BlockEntity> T blockEntity(GameTestHelper helper, BlockPos pos, Class<T> type) {
        BlockEntity entity = helper.getBlockEntity(pos);
        if (!type.isInstance(entity)) {
            helper.fail("Expected a " + type.getSimpleName() + " at " + pos + ", found " + entity);
        }
        return type.cast(entity);
    }

    static List<ItemStack> drops(GameTestHelper helper) {
        AABB around = new AABB(helper.absolutePos(PLANT)).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).stream().map(ItemEntity::getItem).toList();
    }

    static ItemStack greenCoffee(CoffeeBatch batch) {
        ItemStack stack = new ItemStack(ModItems.GREEN_COFFEE.get(), 5);
        stack.set(ModDataComponents.BATCH.get(), batch);
        return stack;
    }

    static boolean allTranslated(Component component, Language language) {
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

    static ItemStack fineCherries(int count) {
        ItemStack cherries = new ItemStack(ModItems.ARABICA_CHERRIES.get(), count);
        cherries.set(ModDataComponents.GENETICS.get(), STOCK);
        cherries.set(ModDataComponents.FRUIT_QUALITY.get(), FruitGrade.FINE);
        return cherries;
    }

    static final CoffeeBatch GREEN = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11);

    static ItemStack green(int count) {
        ItemStack stack = new ItemStack(ModItems.GREEN_COFFEE.get(), count);
        stack.set(ModDataComponents.BATCH.get(), GREEN);
        return stack;
    }

    static final CoffeeBatch ROASTED = BATCH.withMoisture(1.6).withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42));

    static ItemStack roasted(int count) {
        ItemStack stack = new ItemStack(ModItems.ROASTED_COFFEE.get(), count);
        stack.set(ModDataComponents.BATCH.get(), ROASTED);
        return stack;
    }

    static final CoffeeBatch GROUND_BATCH = HandGrinder.grind(ROASTED, GrindSize.COARSE);

    static ItemStack groundCoffee(int count) {
        ItemStack stack = new ItemStack(ModItems.GROUND_COFFEE.get(), count);
        stack.set(ModDataComponents.BATCH.get(), GROUND_BATCH);
        return stack;
    }

    static ItemStack waterBottle() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    static void hold(Player player, ItemStack stack) {
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
    }

    static final class MessagePlayer extends Player {
        private final List<Component> messages = new ArrayList<>();

        MessagePlayer(GameTestHelper helper) {
            super(helper.getLevel(), BlockPos.ZERO, 0, new GameProfile(UUID.randomUUID(), "test-messages"));
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        @Override
        public void sendSystemMessage(Component message) {
            this.messages.add(message);
        }

        @Override
        public void displayClientMessage(Component message, boolean overlay) {
            this.messages.add(message);
        }

        List<String> takeMessageKeys(GameTestHelper helper) {
            List<String> keys = new ArrayList<>();
            for (Component message : this.messages) {
                helper.assertTrue(allTranslated(message, Language.getInstance()), "untranslated message: " + message);
                if (message.getContents() instanceof TranslatableContents translatable) {
                    keys.add(translatable.getKey());
                }
            }
            this.messages.clear();
            return keys;
        }
    }

    static final CoffeeBatch BREWED = PourOver.brew(GROUND_BATCH, 1, 1);

    static final CoffeeBatch BURNT_ROAST = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.SPECIALTY)
            .withMoisture(RoastSimulator.DRY_MOISTURE).withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4));

    // What closing and reopening the world does to a block entity: the chunk saves it to its region file, compressed,
    // and on loading creates a new one from that against the block state saved with the chunk. The new one takes the
    // old one's place, ticker included, so whatever the test does next happens to the reopened station.
    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> T reopen(GameTestHelper helper, T entity) {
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
}
