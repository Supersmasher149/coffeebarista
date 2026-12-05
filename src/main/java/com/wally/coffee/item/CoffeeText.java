package com.wally.coffee.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingState;
import com.wally.coffee.sim.drying.DryingStatus;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastPhase;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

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

    // Plain words first (brew, roast, grind, origin and grade), the numbers behind them after
    public static List<Component> batch(CoffeeBatch batch) {
        List<Component> lines = new ArrayList<>(6);
        batch.brew().ifPresent(brew -> lines.add(brew(brew)));
        batch.roast().ifPresent(roast -> lines.add(roast(roast)));
        batch.grind().ifPresent(grind -> lines.add(grind(grind)));
        lines.add(Component.translatable("coffeebarista.batch.origin", species(batch.species()),
                Component.translatable("coffeebarista.grade." + batch.sourceGrade().id())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("coffeebarista.batch.quality", grade(batch.grade()), Math.round(batch.quality()))
                .withStyle(ChatFormatting.GRAY));
        // A cup of coffee is nearly all water; the beans' moisture means nothing once brewed
        if (batch.brew().isEmpty()) {
            lines.add(Component.translatable("coffeebarista.batch.moisture", percent(batch.moisture()))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        return List.copyOf(lines);
    }

    // "Medium roast", or "Defective roast (burnt)"
    public static Component roast(Roast roast) {
        return roastOutcome(roast.outcome(), roast.defect()).withStyle(roast.defective() ? ChatFormatting.RED : ChatFormatting.GOLD);
    }

    public static MutableComponent roastOutcome(RoastOutcome outcome, RoastDefect defect) {
        return defect == RoastDefect.NONE
                ? Component.translatable("coffeebarista.roast.outcome." + outcome.id())
                : Component.translatable("coffeebarista.roast.defective", Component.translatable("coffeebarista.roast.defect." + defect.id()));
    }

    // "Medium grind, 76% even"
    public static Component grind(Grind grind) {
        return Component.translatable("coffeebarista.grind.line", grindSize(grind.size()), Math.round(grind.consistency()))
                .withStyle(ChatFormatting.GOLD);
    }

    // "Extraction: 19.7% of the dose, 1.18% strength, tastes balanced"
    public static Component extraction(Extraction extraction) {
        return Component.translatable("coffeebarista.brew.extraction", String.format(Locale.ROOT, "%.1f", extraction.yield()),
                String.format(Locale.ROOT, "%.2f", extraction.strength()), flavour(extraction.flavour()))
                .withStyle(ChatFormatting.GOLD);
    }

    public static Component flavour(Flavour flavour) {
        return Component.translatable("coffeebarista.flavour." + flavour.id());
    }

    // "Pour-over: 15 g to 250 ml (1:16.7), 3:27"
    public static Component brew(Brew brew) {
        long seconds = Math.round(brew.seconds());
        return Component.translatable("coffeebarista.brew.line", whole(brew.dose()), whole(brew.water()),
                String.format(Locale.ROOT, "%.1f", brew.ratio()), String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60))
                .withStyle(ChatFormatting.GOLD);
    }

    private static String whole(double value) {
        return String.valueOf(Math.round(value));
    }

    public static Component grindSize(GrindSize size) {
        return Component.translatable("coffeebarista.grind.size." + size.id());
    }

    public static Component roastPhase(RoastPhase phase) {
        return Component.translatable("coffeebarista.roast.phase." + phase.id());
    }

    public static Component roastHeat(RoastHeat heat) {
        return Component.translatable("coffeebarista.roast.heat." + heat.id());
    }

    public static Component dryingStatus(DryingStatus status) {
        return Component.translatable("coffeebarista.drying.status." + status.id());
    }

    public static Component stillDrying(DryingState state) {
        return Component.translatable("coffeebarista.drying.not_ready", percent(state.moisture));
    }

    // What to do next with a stack of dried cherries
    public static Component hulling(CoffeeBatch batch) {
        return DryingBatches.hullable(batch)
                ? Component.translatable("coffeebarista.drying.hull").withStyle(ChatFormatting.GREEN)
                : Component.translatable("coffeebarista.drying.too_wet").withStyle(ChatFormatting.RED);
    }

    private static String percent(double moisture) {
        return String.format(Locale.ROOT, "%.1f", moisture);
    }
}
