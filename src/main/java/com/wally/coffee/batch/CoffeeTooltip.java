package com.wally.coffee.batch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The tooltip lines of an item carrying a coffee batch. Only text: the client decides whether Shift is held and adds
 * the lines, so this class stays free of {@code net.minecraft.client} and can be tested without a game.
 *
 * <p>The short form shows what matters at the batch's stage: species and grade, moisture before roasting, the roast,
 * the grind, and for a cup how it tastes. Holding Shift shows the numbers behind it.
 */
public final class CoffeeTooltip {
    private CoffeeTooltip() {}

    /**
     * @param driedCherries whether the batch sits on dried cherries, which also say whether they can be hulled yet
     * @param detailed      whether Shift is held, or the player chose to always see the details
     */
    public static List<Component> lines(CoffeeBatch batch, boolean driedCherries, boolean detailed) {
        List<Component> lines = detailed ? detailed(batch) : brief(batch);
        if (driedCherries) {
            lines.add(CoffeeText.hulling(batch));
        }
        if (!detailed) {
            lines.add(Component.translatable("coffeebarista.tooltip.more").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        return List.copyOf(lines);
    }

    // "Tastes balanced" / "Medium roast" / "Medium grind, 76% even", then "Robusta, Fine grade" and moisture
    private static List<Component> brief(CoffeeBatch batch) {
        List<Component> lines = new ArrayList<>(5);
        batch.extraction().ifPresent(extraction -> lines.add(taste(extraction.flavour())));
        if (batch.brew().isEmpty()) {
            batch.grind().ifPresent(grind -> lines.add(CoffeeText.grind(grind)));
            batch.roast().ifPresent(roast -> lines.add(CoffeeText.roast(roast)));
        }
        lines.add(Component.translatable("coffeebarista.tooltip.summary", CoffeeText.species(batch.species()), CoffeeText.grade(batch.grade()))
                .withStyle(ChatFormatting.GRAY));
        // Moisture is what the player works on until the beans are hulled; roasting drives the rest off
        if (batch.roast().isEmpty()) {
            lines.add(moisture(batch));
        }
        return lines;
    }

    // Plain words first (brew, taste, roast, grind, origin and grade), the numbers behind them after
    private static List<Component> detailed(CoffeeBatch batch) {
        List<Component> lines = new ArrayList<>(10);
        batch.brew().ifPresent(brew -> lines.add(CoffeeText.brew(brew)));
        batch.extraction().ifPresent(extraction -> lines.addAll(extraction(extraction)));
        batch.roast().ifPresent(roast -> lines.add(CoffeeText.roast(roast)));
        batch.grind().ifPresent(grind -> lines.add(CoffeeText.grind(grind)));
        lines.add(Component.translatable("coffeebarista.batch.origin", CoffeeText.species(batch.species()),
                Component.translatable("coffeebarista.grade." + batch.sourceGrade().id())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("coffeebarista.batch.quality", CoffeeText.grade(batch.grade()), Math.round(batch.quality()))
                .withStyle(ChatFormatting.GRAY));
        // A cup of coffee is nearly all water; the beans' moisture means nothing once brewed
        if (batch.brew().isEmpty()) {
            lines.add(moisture(batch));
        }
        return lines;
    }

    // "Tastes sour", "Sharp and thin. Grind finer to draw out more.", yield and strength against their ideal ranges
    private static List<Component> extraction(Extraction extraction) {
        return List.of(
                taste(extraction.flavour()),
                Component.translatable("coffeebarista.flavour.note." + extraction.flavour().id())
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
                Component.translatable("coffeebarista.tooltip.yield", decimal(extraction.yield(), 1),
                        decimal(Extraction.IDEAL_YIELD_LOW, 0), decimal(Extraction.IDEAL_YIELD_HIGH, 0))
                        .withStyle(within(extraction.yield(), Extraction.IDEAL_YIELD_LOW, Extraction.IDEAL_YIELD_HIGH)),
                Component.translatable("coffeebarista.tooltip.strength", decimal(extraction.strength(), 2),
                        decimal(Extraction.IDEAL_STRENGTH_LOW, 2), decimal(Extraction.IDEAL_STRENGTH_HIGH, 2))
                        .withStyle(within(extraction.strength(), Extraction.IDEAL_STRENGTH_LOW, Extraction.IDEAL_STRENGTH_HIGH)));
    }

    private static Component taste(Flavour flavour) {
        return Component.translatable("coffeebarista.tooltip.taste", CoffeeText.flavour(flavour))
                .withStyle(flavour == Flavour.BALANCED ? ChatFormatting.GREEN : ChatFormatting.GOLD);
    }

    private static Component moisture(CoffeeBatch batch) {
        return Component.translatable("coffeebarista.batch.moisture", decimal(batch.moisture(), 1)).withStyle(ChatFormatting.DARK_AQUA);
    }

    private static ChatFormatting within(double value, double low, double high) {
        return value >= low && value <= high ? ChatFormatting.GRAY : ChatFormatting.GOLD;
    }

    private static String decimal(double value, int places) {
        return String.format(Locale.ROOT, "%." + places + "f", value);
    }
}
