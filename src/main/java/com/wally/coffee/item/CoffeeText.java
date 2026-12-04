package com.wally.coffee.item;

import java.util.List;
import java.util.Locale;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

// Shared wording for tooltips and the loupe
public final class CoffeeText {
    private CoffeeText() {}

    public static List<Component> genetics(Genetics genetics) {
        return List.of(
                Component.translatable("coffeebarista.genetics.variety", genetics.varietyCode(), genetics.generation())
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable("coffeebarista.genetics.growth", genetics.vigor(), genetics.yield(), genetics.quality())
                        .withStyle(ChatFormatting.DARK_GRAY),
                Component.translatable("coffeebarista.genetics.hardiness", genetics.droughtTolerance(), genetics.temperatureTolerance(),
                        genetics.diseaseResistance()).withStyle(ChatFormatting.DARK_GRAY));
    }

    public static Component grade(FruitGrade grade) {
        return Component.translatable("coffeebarista.grade." + grade.id()).withStyle(ChatFormatting.GOLD);
    }

    public static Component species(Species species) {
        return Component.translatable("coffeebarista.species." + species.id());
    }

    // Plain words first (origin and grade), the numbers behind them after
    public static List<Component> batch(CoffeeBatch batch) {
        return List.of(
                Component.translatable("coffeebarista.batch.origin", species(batch.species()),
                        Component.translatable("coffeebarista.grade." + batch.sourceGrade().id())).withStyle(ChatFormatting.GRAY),
                Component.translatable("coffeebarista.batch.quality", grade(batch.grade()), Math.round(batch.quality()))
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable("coffeebarista.batch.moisture", String.format(Locale.ROOT, "%.1f", batch.moisture()))
                        .withStyle(ChatFormatting.DARK_AQUA));
    }
}
