package com.wally.coffee.item;

import java.util.Locale;

import com.wally.coffee.block.CoffeePlantBlockEntity;
import com.wally.coffee.block.DryingRackBlockEntity;
import com.wally.coffee.block.EnvironmentSampler;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.plant.Environment;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthSimulator;
import com.wally.coffee.sim.plant.PlantState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

// Reports everything a coffee plant or drying rack is tracking
public class CoffeeLoupeItem extends Item {
    public CoffeeLoupeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof DryingRackBlockEntity rack) {
            Player player = context.getPlayer();
            if (player != null && context.getLevel() instanceof ServerLevel level) {
                report(player, rack, EnvironmentSampler.sampleDrying(level, context.getClickedPos()));
            }
            return InteractionResult.SUCCESS;
        }
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CoffeePlantBlockEntity entity)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null && context.getLevel() instanceof ServerLevel level) {
            report(player, entity, EnvironmentSampler.sample(level, context.getClickedPos()));
        }
        return InteractionResult.SUCCESS;
    }

    private static void report(Player player, CoffeePlantBlockEntity entity, Environment env) {
        Genetics genetics = entity.genetics();
        PlantState plant = entity.plant();

        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.title", entity.getBlockState().getBlock().getName())
                .withStyle(ChatFormatting.GREEN));
        CoffeeText.genetics(genetics).forEach(player::sendSystemMessage);
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.stage",
                Component.translatable("coffeebarista.stage." + plant.stage.id()),
                percent(plant.progress / plant.stage.duration())));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.health", whole(plant.health), whole(plant.stress),
                Component.translatable("coffeebarista.condition." + plant.condition().id())));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.supply", whole(plant.hydration), whole(plant.nutrients)));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.climate", String.format("%.2f", env.effectiveTemperature()),
                env.altitude(), env.light(), Component.translatable("coffeebarista.loupe." + (env.shaded() ? "shade" : "sun"))));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.ground",
                Component.translatable("coffeebarista.soil." + env.soil().name().toLowerCase(java.util.Locale.ROOT)),
                Component.translatable("coffeebarista.loupe." + (env.waterNearby() || env.raining() ? "wet" : "dry")),
                percent(GrowthSimulator.fit(genetics, plant, env))));
        if (plant.samples > 0) {
            player.sendSystemMessage(Component.translatable("coffeebarista.loupe.fruit",
                    CoffeeText.grade(FruitGrade.fromScore(plant.averageQuality()))));
        }
    }

    private static void report(Player player, DryingRackBlockEntity rack, DryingConditions conditions) {
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.title", rack.getBlockState().getBlock().getName())
                .withStyle(ChatFormatting.GREEN));
        player.sendSystemMessage(Component.translatable("coffeebarista.drying.air",
                Component.translatable("coffeebarista.loupe." + (conditions.inSun() ? "sun" : "shade")),
                Component.translatable("coffeebarista.drying." + (conditions.wet() ? "rained_on" : "kept_dry"))));
        if (rack.lots().isEmpty()) {
            player.sendSystemMessage(Component.translatable("coffeebarista.drying.empty"));
        }
        for (DryingRackBlockEntity.Lot lot : rack.lots()) {
            CoffeeBatch origin = lot.origin();
            CoffeeBatch now = DryingBatches.toBatch(lot.state(), origin.species(), origin.sourceGrade());
            player.sendSystemMessage(Component.translatable("coffeebarista.drying.lot", lot.cherries().getCount(),
                    CoffeeText.species(origin.species()), String.format(Locale.ROOT, "%.1f", now.moisture()),
                    CoffeeText.dryingStatus(lot.status()), CoffeeText.grade(now.grade())));
            if (DryingBatches.mouldy(lot.state())) {
                player.sendSystemMessage(Component.translatable("coffeebarista.drying.mouldy").withStyle(ChatFormatting.RED));
            }
            // Only an estimate: it assumes the present conditions hold
            DryingSimulator.ticksUntilDried(lot.state(), origin.species(), conditions).ifPresent(ticks -> {
                if (ticks > 0) {
                    player.sendSystemMessage(Component.translatable("coffeebarista.drying.eta", (ticks + 1199) / 1200)
                            .withStyle(ChatFormatting.GRAY));
                }
            });
        }
    }

    private static int whole(double value) {
        return (int) Math.round(value);
    }

    private static int percent(double fraction) {
        return (int) Math.round(Math.clamp(fraction, 0, 1) * 100);
    }
}
