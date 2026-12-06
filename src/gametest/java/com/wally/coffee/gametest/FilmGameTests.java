package com.wally.coffee.gametest;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.world.EnvironmentSampler;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.GrowthStage;

import net.minecraft.commands.CommandResultCallback;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.FunctionInstantiationException;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.commands.execution.ExecutionContext;
import net.minecraft.commands.execution.TraceCallbacks;
import net.minecraft.commands.functions.InstantiatedFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// The promo filming functions under data/coffeebarista/function/film (promo/FILMING.md), which only dev runs load:
// build.gradle keeps them out of the jar. A function with a line that doesn't parse is dropped whole, so each must
// exist; each then runs as a player and must report no errors, also from the functions it calls, and build its shot.
final class FilmGameTests {
    private static final List<String> FUNCTIONS = List.of("setup", "roast", "rain", "loupe", "robusta", "cafe", "reset");
    // A scene clears 19 x 14 x 21 blocks from 4 behind where it is run, so this keeps the test's own block (just behind
    // the test's corner) standing. The test runs in a batch of its own (GameTestSupport.ALONE), so no other test is near.
    private static final BlockPos SCENE = new BlockPos(0, 0, 6);

    private FilmGameTests() {}

    static void addTests() {
        GameTestSupport.test("film_functions_build_their_scenes", FilmGameTests::filmFunctionsBuildTheirScenes);
    }

    static void filmFunctionsBuildTheirScenes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(SCENE);
        // Forcing a chunk loads it at once, so the scenes' blocks can be placed in the chunks around the test's own
        List<ChunkPos> forced = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(origin.getX() - 10); x <= SectionPos.blockToSectionCoord(origin.getX() + 10); x++) {
            for (int z = SectionPos.blockToSectionCoord(origin.getZ() - 5); z <= SectionPos.blockToSectionCoord(origin.getZ() + 17); z++) {
                level.setChunkForced(x, z, true);
                forced.add(new ChunkPos(x, z));
            }
        }
        compilesInSingleplayer(helper, level.getServer());
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        buildScenes(helper, player, origin, forced);
        helper.succeed();
    }

    private static void buildScenes(GameTestHelper helper, ServerPlayer player, BlockPos origin, List<ChunkPos> forced) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        // The functions change the whole world's time, weather and rules: put them back for the other tests
        GameRules rules = level.getGameRules().copy(level.enabledFeatures());
        WeatherData weather = level.getWeatherData();
        int clearTime = weather.getClearWeatherTime();
        int rainTime = weather.getRainTime();
        boolean raining = weather.isRaining();
        boolean thundering = weather.isThundering();
        long time = level.getDefaultClockTime();

        try {
            player.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            // The test server already stops these, and a rule set to what it already is reports an error
            level.getGameRules().set(GameRules.ADVANCE_TIME, true, server);
            level.getGameRules().set(GameRules.ADVANCE_WEATHER, true, server);
            level.getGameRules().set(GameRules.SPAWN_MOBS, true, server);
            for (String name : FUNCTIONS) {
                // Reset is run from elsewhere: it clears the last scene wherever that was built
                run(helper, server, player, name.equals("reset") ? origin.offset(0, 0, -40) : origin, name);
                switch (name) {
                    case "setup" -> {
                        helper.assertTrue(!level.getGameRules().get(GameRules.ADVANCE_TIME), "setup stops the daylight cycle");
                        helper.assertTrue(!level.getGameRules().get(GameRules.ADVANCE_WEATHER), "setup stops the weather cycle");
                        helper.assertTrue(!level.getGameRules().get(GameRules.SPAWN_MOBS), "setup stops mobs spawning");
                        helper.assertTrue(!level.getWeatherData().isRaining(), "setup clears the sky");
                    }
                    case "roast" -> {
                        assertBlock(helper, level, origin.offset(0, 0, 6), Blocks.MAGMA_BLOCK, name);
                        assertBlock(helper, level, origin.offset(0, 1, 6), ModBlocks.ROASTING_PAN.get(), name);
                        ItemStack green = only(helper, player, ModItems.GREEN_COFFEE.get(), name);
                        CoffeeBatch batch = green.get(ModDataComponents.BATCH.get());
                        helper.assertTrue(green.getCount() == 16 && batch != null && batch.moisture() == 11
                                && batch.sourceGrade() == FruitGrade.FINE && batch.roast().isEmpty(), "roast gives 16 fine green coffee at 11% moisture");
                    }
                    case "rain" -> {
                        assertBlock(helper, level, origin.offset(-2, 0, 6), ModBlocks.DRYING_RACK.get(), name);
                        assertBlock(helper, level, origin.offset(2, 0, 6), ModBlocks.DRYING_RACK.get(), name);
                        helper.assertTrue(level.getWeatherData().isRaining(), "rain turns rain on");
                        helper.assertTrue(level.getBlockState(origin.offset(0, 1, 6)).isAir() && level.getBlockState(origin.offset(0, 0, 8)).isAir(),
                                "rain clears the roast scene first");
                        int cherries = count(player, ModItems.ARABICA_CHERRIES.get());
                        helper.assertTrue(cherries == 128, "rain gives two stacks of cherries, not " + cherries);
                        helper.assertTrue(player.getInventory().getItem(0).get(ModDataComponents.FRUIT_QUALITY.get()) == FruitGrade.FINE,
                                "rain's cherries are fine");
                        // What the racks themselves will see once the rain sets in
                        helper.assertTrue(EnvironmentSampler.sampleDrying(level, origin.offset(-2, 0, 6)).sheltered(), "the left rack is under a roof");
                        helper.assertTrue(!EnvironmentSampler.sampleDrying(level, origin.offset(2, 0, 6)).sheltered(), "the right rack is in the open");
                    }
                    case "loupe" -> {
                        BlockPos shrub = origin.offset(0, 0, 6);
                        assertBlock(helper, level, shrub, ModBlocks.ARABICA_PLANT.get(), name);
                        helper.assertTrue(level.getBlockEntity(shrub) instanceof CoffeePlantBlockEntity plant
                                && plant.plant().stage == GrowthStage.RIPE && plant.plant().pollination > 0.5
                                && plant.plant().averageQuality() >= 60 && plant.genetics().quality() == 8,
                                "loupe's shrub is ripe, pollinated and of good stock");
                        helper.assertTrue(level.getBlockState(shrub).getValue(CoffeePlantBlock.CONDITION) == CoffeePlantBlock.Condition.HEALTHY,
                                "loupe's shrub looks healthy");
                        helper.assertTrue(level.getBlockState(shrub.below()).is(Blocks.PODZOL), "loupe's shrub is on rich soil");
                        only(helper, player, ModItems.COFFEE_LOUPE.get(), name);
                        CoffeeBatch cup = only(helper, player, ModItems.BREWED_COFFEE.get(), name).get(ModDataComponents.BATCH.get());
                        helper.assertTrue(cup != null && cup.extraction().isPresent() && cup.extraction().get().flavour() == Flavour.BALANCED,
                                "loupe gives a balanced cup");
                    }
                    case "robusta" -> {
                        BlockPos lone = origin.offset(-6, 0, 6);
                        BlockPos pair = origin.offset(4, 0, 6);
                        for (BlockPos plant : List.of(lone, pair, origin.offset(6, 0, 6))) {
                            assertBlock(helper, level, plant, ModBlocks.ROBUSTA_PLANT.get(), name);
                            helper.assertTrue(level.getBlockEntity(plant) instanceof CoffeePlantBlockEntity entity
                                    && entity.plant().stage == GrowthStage.JUVENILE, "robusta's shrubs are all juvenile");
                        }
                        // Once grown, the pair share pollen and the lone shrub gets none
                        for (BlockPos plant : List.of(lone, pair, origin.offset(6, 0, 6))) {
                            ((CoffeePlantBlockEntity) level.getBlockEntity(plant)).plant().stage = GrowthStage.FLOWERING;
                        }
                        helper.assertTrue(EnvironmentSampler.pollenDonors(level, lone).isEmpty(), "the lone Robusta gets no pollen");
                        helper.assertTrue(EnvironmentSampler.pollenDonors(level, pair).size() == 1, "the pair share pollen");
                        only(helper, player, ModItems.COFFEE_LOUPE.get(), name);
                    }
                    case "cafe" -> {
                        assertBlock(helper, level, origin.offset(-3, 1, 6), ModBlocks.DRYING_RACK.get(), name);
                        assertBlock(helper, level, origin.offset(-1, 1, 6), ModBlocks.ROASTING_PAN.get(), name);
                        assertBlock(helper, level, origin.offset(-1, 0, 6), Blocks.MAGMA_BLOCK, name);
                        assertBlock(helper, level, origin.offset(1, 1, 6), ModBlocks.HAND_GRINDER.get(), name);
                        assertBlock(helper, level, origin.offset(3, 1, 6), ModBlocks.POUR_OVER_BREWER.get(), name);
                        helper.assertTrue(level.getBlockEntity(origin.offset(5, 0, 6)) instanceof ChestBlockEntity, "cafe has a chest");
                        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(origin.offset(5, 0, 6));
                        List<Item> items = new ArrayList<>();
                        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                            ItemStack stack = chest.getItem(slot);
                            if (!stack.isEmpty()) {
                                items.add(stack.getItem());
                                boolean processed = !stack.is(ModItems.ARABICA_CHERRIES.get()) && !stack.is(ModItems.COFFEE_CUP.get())
                                        && !stack.is(net.minecraft.world.item.Items.POTION) && !stack.is(net.minecraft.world.item.Items.PAPER);
                                helper.assertTrue(!processed || stack.has(ModDataComponents.BATCH.get()), stack + " in the chest carries a batch");
                            }
                        }
                        for (Item item : List.of(ModItems.ARABICA_CHERRIES.get(), ModItems.DRIED_CHERRIES.get(), ModItems.GREEN_COFFEE.get(),
                                ModItems.ROASTED_COFFEE.get(), ModItems.GROUND_COFFEE.get(), net.minecraft.world.item.Items.POTION,
                                ModItems.COFFEE_CUP.get())) {
                            helper.assertTrue(items.contains(item), "cafe's chest holds " + item);
                        }
                        CoffeeBatch ground = chest.getItem(4).get(ModDataComponents.BATCH.get());
                        helper.assertTrue(ground != null && ground.grind().isPresent() && ground.roast().isPresent(), "cafe's ground coffee is ground");
                        helper.assertTrue(player.getInventory().isEmpty(), "cafe leaves the player's hands free");
                        helper.assertTrue(lastScene(server).equals(origin), "a scene remembers where it was built, not " + lastScene(server));
                    }
                    case "reset" -> {
                        helper.assertTrue(!level.getWeatherData().isRaining(), "reset clears the sky");
                        helper.assertTrue(level.getBlockState(origin.offset(5, 0, 6)).isAir()
                                && level.getBlockState(origin.offset(-1, 1, 6)).isAir(), "reset removes the last scene");
                        helper.assertTrue(lastScene(server) == null, "reset forgets the scene");
                        helper.assertTrue(level.getEntitiesOfClass(Marker.class, new AABB(origin).inflate(32)).isEmpty(),
                                "the scenes leave no markers behind");
                    }
                    default -> throw new IllegalStateException(name);
                }
            }
        } finally {
            level.getGameRules().setAll(rules, server);
            server.setWeatherParameters(clearTime, rainTime, raining, thundering);
            level.dimensionType().defaultClock().ifPresent(clock -> level.clockManager().setTotalTicks(clock, time));
            for (ChunkPos chunk : forced) {
                level.setChunkForced(chunk.x(), chunk.z(), false);
            }
        }
    }

    // This server compiles functions at the owner's permission level, but singleplayer (runClient) only at a game master's,
    // where a line needing more (such as /tick) doesn't parse. Compile each film function the way singleplayer does.
    private static void compilesInSingleplayer(GameTestHelper helper, MinecraftServer server) {
        CommandSourceStack singleplayer = Commands.createCompilationContext(LevelBasedPermissionSet.GAMEMASTER);
        Map<Identifier, Resource> files = server.getResourceManager().listResources("function/film",
                file -> file.getNamespace().equals(CoffeeBarista.MODID) && file.getPath().endsWith(".mcfunction"));
        helper.assertTrue(files.size() >= FUNCTIONS.size(), "the film functions are on the resource path: " + files.keySet());
        files.forEach((file, resource) -> {
            Identifier id = file.withPath(path -> path.substring("function/".length(), path.length() - ".mcfunction".length()));
            try (BufferedReader reader = resource.openAsReader()) {
                CommandFunction.fromLines(id, server.getFunctions().getDispatcher(), singleplayer, reader.lines().toList());
            } catch (IOException | IllegalArgumentException e) {
                helper.fail(id + " doesn't load in singleplayer: " + e.getMessage());
            }
        });
    }

    // Runs a film function the way /function does for a player standing at origin, collecting every error it reports
    private static void run(GameTestHelper helper, MinecraftServer server, ServerPlayer player, BlockPos origin, String name) {
        Identifier id = Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, "film/" + name);
        var function = server.getFunctions().get(id);
        helper.assertTrue(function.isPresent(), id + " loads (a line that doesn't parse drops the whole function; see the log)");
        List<String> errors = new ArrayList<>();
        CommandSource collector = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                errors.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return false;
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
        CommandSourceStack source = player.createCommandSourceStack().withSource(collector)
                .withPosition(Vec3.atBottomCenterOf(origin)).withPermission(LevelBasedPermissionSet.GAMEMASTER);
        // A tracer hears every error, also those in functions called through execute, which run forked and report nothing
        TraceCallbacks tracer = new TraceCallbacks() {
            @Override
            public void onCommand(int depth, String command) {}

            @Override
            public void onReturn(int depth, String command, int result) {}

            @Override
            public void onError(String message) {
                errors.add(message);
            }

            @Override
            public void onCall(int depth, Identifier called, int size) {}

            @Override
            public void close() {}
        };
        try {
            InstantiatedFunction<CommandSourceStack> instance = function.get().instantiate(null, server.getFunctions().getDispatcher());
            Commands.executeCommandInContext(source, context -> {
                context.tracer(tracer);
                ExecutionContext.queueInitialFunctionCall(context, instance, source, CommandResultCallback.EMPTY);
            });
        } catch (FunctionInstantiationException e) {
            errors.add(e.messageComponent().getString());
        }
        // Commands that find nothing to do report it as an error: a fill over blocks that are already right, or clearing an
        // empty inventory. Retakes run into both, and they change nothing.
        errors.removeIf(error -> error.equals(Component.translatable("clear.failed.single", player.getDisplayName()).getString()));
        errors.removeIf(error -> error.equals(Component.translatable("commands.fill.failed").getString()));
        helper.assertTrue(errors.isEmpty(), id + " runs without errors: " + errors);
    }

    // Where the last scene was built, as the functions keep it in command storage, or null once forgotten
    private static BlockPos lastScene(MinecraftServer server) {
        CompoundTag film = server.getCommandStorage().get(Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, "film"));
        return film.getCompound("last").map(last -> new BlockPos(last.getIntOr("x", 0), last.getIntOr("y", 0), last.getIntOr("z", 0)))
                .orElse(null);
    }

    private static void assertBlock(GameTestHelper helper, ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block, String scene) {
        helper.assertTrue(level.getBlockState(pos).is(block), scene + " places " + block + " at " + pos + ", found " + level.getBlockState(pos));
    }

    // The single stack of an item the player was given
    private static ItemStack only(GameTestHelper helper, ServerPlayer player, Item item, String scene) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                return player.getInventory().getItem(slot);
            }
        }
        helper.fail(scene + " gives " + item);
        return ItemStack.EMPTY;
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }
}
