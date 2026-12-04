package com.wally.coffee.item;

import java.util.List;

import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;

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
}
