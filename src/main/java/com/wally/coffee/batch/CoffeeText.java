package com.wally.coffee.batch;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModSpecies;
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
import com.wally.coffee.world.EnvironmentSampler;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

// Shared wording for tooltips, the loupe and station messages
public final class CoffeeText {
    private CoffeeText() {}

    public static List<Component> genetics(Genetics genetics) {
        List<Component> lines = new java.util.ArrayList<>(List.of(
                Component.translatable("coffeebarista.genetics.variety", genetics.varietyCode(), genetics.generation())
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable("coffeebarista.genetics.growth", genetics.vigor(), genetics.yield(), genetics.quality())
                        .withStyle(ChatFormatting.DARK_GRAY),
                Component.translatable("coffeebarista.genetics.hardiness", genetics.droughtTolerance(), genetics.temperatureTolerance(),
                        genetics.diseaseResistance()).withStyle(ChatFormatting.DARK_GRAY)));
        // A species that can't pollinate itself sets little fruit alone, which players can't see coming
        if (!genetics.species().selfFertile()) {
            lines.add(Component.translatable("coffeebarista.genetics.partner", species(genetics.species()),
                    EnvironmentSampler.POLLEN_RANGE, EnvironmentSampler.POLLEN_HEIGHT).withStyle(ChatFormatting.YELLOW));
        }
        return List.copyOf(lines);
    }

    public static Component grade(FruitGrade grade) {
        return Component.translatable("coffeebarista.grade." + grade.id()).withStyle(ChatFormatting.GOLD);
    }

    public static Component species(Species species) {
        return Component.translatable("coffeebarista.species." + species.id());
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

    // "Extraction yield 19.7%, strength 1.18% TDS, tastes balanced"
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
        return Component.translatable("coffeebarista.brew.line", whole(brew.dose()), whole(brew.water()),
                String.format(Locale.ROOT, "%.1f", brew.ratio()), clock(brew.seconds()))
                .withStyle(ChatFormatting.GOLD);
    }

    // A time in model seconds as minutes and seconds, "3:27", the way every brewing and roasting time is shown
    public static String clock(double seconds) {
        long whole = Math.round(seconds);
        return String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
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

    // Where coffee that is not yet ready for the pan or grinder should go instead
    public static Optional<Component> beforeRoastingHint(ItemStack stack) {
        if (ModSpecies.all().stream().anyMatch(entry -> stack.is(entry.beans().get()))) {
            return Optional.of(Component.translatable("coffeebarista.roast.planting_beans"));
        }
        if (stack.is(ModItems.DRIED_CHERRIES.get())) {
            return CoffeeBatches.fromCherries(stack).map(CoffeeText::hulling)
                    .or(() -> Optional.of(Component.translatable("coffeebarista.roast.missing_cherry_batch")));
        }
        if (ModSpecies.ofCherries(stack).isPresent()) {
            return Optional.of(Component.translatable("coffeebarista.roast.fresh_cherries"));
        }
        return Optional.empty();
    }

    private static String percent(double moisture) {
        return String.format(Locale.ROOT, "%.1f", moisture);
    }
}
