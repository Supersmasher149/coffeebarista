package com.wally.coffee.gametest.dev;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.PlantCondition;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

// /coffeebarista dev ...: shortcuts for playtesting and filming. It lives in the gametest source set, so only dev runs
// (runClient, runServer) and the gametests have it; the released jar doesn't. Parsing and replies are here, the work
// itself is in DevActions.
public final class DevCommand {
    // How far the player can be from what they look at
    static final double REACH = 8;

    private DevCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(CoffeeBarista.MODID)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("dev")
                        .then(Commands.literal("plant")
                                .then(geneticsNode())
                                .then(Commands.argument("stage", StringArgumentType.word())
                                        .suggests(words(Arrays.stream(GrowthStage.values()).map(GrowthStage::id).toList()))
                                        .executes(context -> plant(context, null))
                                        .then(Commands.argument("condition", StringArgumentType.word())
                                                .suggests(words(Arrays.stream(PlantCondition.values()).map(PlantCondition::id).toList()))
                                                .executes(context -> plant(context, StringArgumentType.getString(context, "condition"))))))
                        .then(Commands.literal("give")
                                .then(Commands.argument("item", StringArgumentType.word())
                                        .suggests(words(DevItems.names()))
                                        .executes(context -> give(context, 1, ""))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 99))
                                                .executes(context -> give(context, IntegerArgumentType.getInteger(context, "count"), ""))
                                                .then(Commands.argument("options", StringArgumentType.greedyString())
                                                        .suggests(DevCommand::suggestOptions)
                                                        .executes(context -> give(context, IntegerArgumentType.getInteger(context, "count"),
                                                                StringArgumentType.getString(context, "options")))))))
                        .then(Commands.literal("station")
                                .then(Commands.literal("finish").executes(context -> finish(context, null))
                                        .then(Commands.argument("roast", StringArgumentType.word())
                                                .suggests(words(DevItems.ROAST_TARGETS))
                                                .executes(context -> finish(context, StringArgumentType.getString(context, "roast"))))))
                        .then(Commands.literal("environment").executes(DevCommand::environment))));
    }

    // genetics <vigor> <yield> <quality> <drought> <temperature> <disease>, nested from the last trait outwards
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> geneticsNode() {
        String[] names = { "vigor", "yield", "quality", "drought", "temperature", "disease" };
        com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> node = trait(names[names.length - 1]).executes(DevCommand::genetics);
        for (int i = names.length - 2; i >= 0; i--) {
            node = trait(names[i]).then(node);
        }
        return Commands.literal("genetics").then(node);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> trait(String name) {
        return Commands.argument(name, IntegerArgumentType.integer(1, 10))
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Stream.of("1", "5", "10"), builder));
    }

    private static SuggestionProvider<CommandSourceStack> words(List<String> words) {
        return (context, builder) -> SharedSuggestionProvider.suggest(words, builder);
    }

    // Suggests the next key=value, one word at a time, for whichever item is being given
    private static java.util.concurrent.CompletableFuture<Suggestions> suggestOptions(CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder) {
        String item = StringArgumentType.getString(context, "item");
        String remaining = builder.getRemaining();
        int space = remaining.lastIndexOf(' ');
        SuggestionsBuilder word = builder.createOffset(builder.getStart() + space + 1);
        String typed = remaining.substring(space + 1);
        int equals = typed.indexOf('=');
        if (equals < 0) {
            return SharedSuggestionProvider.suggest(DevItems.optionKeys(item).stream().map(key -> key + "="), word);
        }
        String key = typed.substring(0, equals);
        SuggestionsBuilder value = builder.createOffset(word.getStart() + equals + 1);
        return SharedSuggestionProvider.suggest(DevItems.optionValues(key), value);
    }

    static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }

    private static void say(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().sendSuccess(() -> Component.literal(message), false);
    }

    // The block the player is looking at
    static BlockPos lookedAt(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        HitResult hit = player.pick(REACH, 1.0F, false);
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            return block.getBlockPos();
        }
        throw error("Not looking at a block (within " + (int) REACH + " blocks).");
    }

    private static int plant(CommandContext<CommandSourceStack> context, String conditionId) throws CommandSyntaxException {
        GrowthStage stage = parse(GrowthStage.values(), GrowthStage::id, StringArgumentType.getString(context, "stage"), "stage");
        PlantCondition condition = conditionId == null ? PlantCondition.HEALTHY
                : parse(PlantCondition.values(), PlantCondition::id, conditionId, "condition");
        CommandSourceStack source = context.getSource();
        BlockPos pos = lookedAt(source);
        say(context, DevActions.plant(source.getLevel(), pos, stage, condition));
        return 1;
    }

    private static int genetics(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        int[] traits = Stream.of("vigor", "yield", "quality", "drought", "temperature", "disease")
                .mapToInt(name -> IntegerArgumentType.getInteger(context, name)).toArray();
        say(context, DevActions.genetics(source.getLevel(), lookedAt(source), traits));
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> context, int count, String options) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String name = StringArgumentType.getString(context, "item");
        Item item = DevItems.item(name);
        ItemStack stack = DevItems.stack(item, name, count, options);
        say(context, DevActions.give(player, stack));
        return 1;
    }

    private static int finish(CommandContext<CommandSourceStack> context, String roast) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        say(context, DevActions.finish(source.getLevel(), lookedAt(source), roast));
        return 1;
    }

    private static int environment(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        say(context, DevActions.environment(source.getLevel(), lookedAt(source)));
        return 1;
    }

    static <T> T parse(T[] values, Function<T, String> id, String word, String what) throws CommandSyntaxException {
        return Arrays.stream(values).filter(value -> id.apply(value).equals(word.toLowerCase(Locale.ROOT))).findFirst()
                .orElseThrow(() -> error("Unknown " + what + " '" + word + "'. Use one of "
                        + String.join(", ", Arrays.stream(values).map(id).toList()) + "."));
    }

}
