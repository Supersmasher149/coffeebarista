package com.wally.coffee.sim.brew;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.grind.Grind;

/**
 * Rules for a pour-over brewer: water poured onto ground coffee in a filter drains through into the carafe below.
 * Players measure in items. Each ground coffee is a {@link #DOSE_PER_GROUNDS} gram dose and each water bottle a
 * {@link #WATER_PER_POUR} millilitre pour, so one of each is the ordinary 1:16.7 cup.
 *
 * <p>How long the water takes to drain is the contact time, which brewing's extraction will build on: finer grinds,
 * deeper beds and more water drain slower, and the fines of an uneven grind clog the filter.
 */
public final class PourOver {
    public static final double DOSE_PER_GROUNDS = 15;
    public static final double WATER_PER_POUR = 250;
    public static final int MAX_GROUNDS = 4;
    public static final int MAX_POURS = 4;
    // A cup holds this much; the carafe fills as many as the brew makes, and always at least one
    public static final double CUP = 200;
    // Spent grounds hold on to about twice their weight of water
    public static final double RETAINED_PER_GRAM = 2;

    // Brewing runs ten times faster than the drawdown it models, so an ordinary cup takes about twenty seconds
    public static final double SECONDS_PER_TICK = 0.5;

    // Drawdown of one pour through one dose, before clogging
    private static final double COARSE_DRAWDOWN = 120;
    private static final double MEDIUM_DRAWDOWN = 180;
    private static final double FINE_DRAWDOWN = 300;
    // Each pour drains a little quicker than the last as the bed settles
    private static final double POUR_EXPONENT = 0.7;
    // How much a grind with no consistency at all would slow the drawdown
    private static final double MAX_CLOGGING = 0.6;

    private PourOver() {}

    /** Whether a batch can brew: it has been ground and not yet brewed. */
    public static boolean brewable(CoffeeBatch batch) {
        return batch.grind().isPresent() && batch.brew().isEmpty();
    }

    /** Seconds for the given water to drain through the given dose of this grind. */
    public static double drawdown(Grind grind, double dose, double water) {
        double base = switch (grind.size()) {
            case COARSE -> COARSE_DRAWDOWN;
            case MEDIUM -> MEDIUM_DRAWDOWN;
            case FINE -> FINE_DRAWDOWN;
        };
        double clogging = 1 + (Grind.MAX_CONSISTENCY - grind.consistency()) / Grind.MAX_CONSISTENCY * MAX_CLOGGING;
        return base * brewScale(dose, water) * clogging;
    }

    /**
     * How much longer than one pour through one dose a brew of this size drains: a deeper bed and more pours take
     * longer. Extraction measures contact time against it, so a bigger brew at the same ratio isn't over-extracted.
     */
    public static double brewScale(double dose, double water) {
        double bed = Math.sqrt(dose / DOSE_PER_GROUNDS);
        double pours = Math.pow(water / WATER_PER_POUR, POUR_EXPONENT);
        return bed * pours;
    }

    /** Drawdown for a filter of {@code grounds} ground coffee and {@code pours} pours of water. */
    public static double drawdown(CoffeeBatch ground, int grounds, int pours) {
        return drawdown(grind(ground), grounds * DOSE_PER_GROUNDS, pours * WATER_PER_POUR);
    }

    /** Game ticks the brewer takes to finish that drawdown. */
    public static int ticks(double drawdownSeconds) {
        return (int) Math.ceil(drawdownSeconds / SECONDS_PER_TICK);
    }

    /** How many cups the brew fills: what drained through, less what the grounds kept, and always at least one. */
    public static int cups(int grounds, int pours) {
        double brewed = pours * WATER_PER_POUR - grounds * DOSE_PER_GROUNDS * RETAINED_PER_GRAM;
        return Math.max(1, (int) (brewed / CUP));
    }

    /**
     * The batch each cup carries: the grounds' batch with the brew added, its {@link Extraction} measured and its
     * quality adjusted for how well the brew came out. Contact time is rounded to the second so cups from the same
     * brew stack.
     */
    public static CoffeeBatch brew(CoffeeBatch ground, int grounds, int pours) {
        if (!brewable(ground)) {
            throw new IllegalArgumentException("only ground, unbrewed coffee can be brewed");
        }
        if (grounds < 1 || grounds > MAX_GROUNDS || pours < 1 || pours > MAX_POURS) {
            throw new IllegalArgumentException("a filter takes 1 to " + MAX_GROUNDS + " grounds and 1 to " + MAX_POURS
                    + " pours, not " + grounds + " and " + pours);
        }
        double seconds = Math.max(1, Math.round(drawdown(ground, grounds, pours)));
        return Extraction.extract(ground.withBrew(new Brew(grounds * DOSE_PER_GROUNDS, pours * WATER_PER_POUR, seconds)));
    }

    private static Grind grind(CoffeeBatch batch) {
        return batch.grind().orElseThrow(() -> new IllegalArgumentException("unground coffee can't be brewed"));
    }
}
