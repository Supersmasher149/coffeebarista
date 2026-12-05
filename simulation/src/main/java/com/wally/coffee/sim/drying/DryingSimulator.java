package com.wally.coffee.sim.drying;

import java.util.EnumSet;
import java.util.OptionalLong;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

/**
 * Natural (whole cherry) drying rules. Nothing here reads or changes the world.
 *
 * <p>Moisture drifts towards the equilibrium the air allows, set by humidity, at a rate set by warmth, sun and
 * humidity: {@code m(t) = eq + (m0 - eq) * e^(-k t)}. Rain on an uncovered batch drives it back up instead. While
 * the cherries are still wet they slowly spoil, so slow, damp drying costs quality. The result is the quality the
 * batch came to the rack with, less what the final moisture (under-dried), the lowest moisture reached (over-dried)
 * and the spoilage cost it.
 *
 * <p>Each step is solved exactly, so one step over 6000 ticks gives the same batch as 6000 steps of one tick. A
 * rack can step only when its conditions change (dawn, dusk, weather) or when someone looks, at the cost of a few
 * {@code exp} calls and no allocation.
 */
public final class DryingSimulator {
    public static final int TICKS_PER_DAY = 24000;

    /** The ideal window for hulling, in percent moisture. */
    public static final double IDEAL_MIN = 10;
    public static final double IDEAL_MAX = 12.5;
    /** Wetter than this, the dried skin won't come away from the beans. */
    public static final double HULLABLE_MAX = 16;

    // Drying speed per day in warm sun at plains humidity. Open plains sun takes fresh cherries to the ideal window in
    // about half a day (10 minutes) when loaded at dawn, like other mods' drying racks and TerraFirmaCraft's drying
    // mat; real coffee takes two to four weeks, which no player waits for.
    private static final double DRY_RATE = 5.8;
    // Night, shade and overcast still dry, more slowly
    private static final double NO_SUN_FACTOR = 0.35;
    // Rain soaks an uncovered batch back towards this moisture
    private static final double REWET_MOISTURE = 35;
    private static final double REWET_RATE = 2;
    // Above this moisture the fruit can mould and over-ferment
    private static final double SPOIL_MOISTURE = 30;
    // Scaled with DRY_RATE, so a lot loses as much to spoilage on its way to dry as it would at any drying speed
    private static final double SPOIL_RATE = 1.0;
    private static final double MOULDY_SPOILAGE = 25;
    // Quality points lost per point of moisture outside the ideal window
    private static final double UNDER_DRIED_PENALTY = 5;
    private static final double OVER_DRIED_PENALTY = 4;

    private DryingSimulator() {}

    public static double freshMoisture(Species species) {
        return switch (species) {
            case ARABICA -> 62;
            case ROBUSTA -> 58;
        };
    }

    /** Advances a batch by {@code ticks} game ticks under unchanging conditions. */
    public static void step(DryingState state, Species species, FruitGrade grade, DryingConditions conditions, long ticks) {
        if (ticks <= 0) {
            return;
        }
        double days = (double) ticks / TICKS_PER_DAY;
        double start = state.moisture;
        double target;
        double rate;
        if (conditions.wet()) {
            // Rain doesn't dry anything, and soaks drier cherries back up
            target = Math.max(start, REWET_MOISTURE);
            rate = REWET_RATE;
        } else {
            target = equilibriumMoisture(conditions);
            rate = dryingRate(species, conditions);
        }
        double end = target + (start - target) * Math.exp(-rate * days);

        state.spoilage += spoilFactor(species, grade, conditions) * timeAbove(SPOIL_MOISTURE, start, target, rate, days);
        state.moisture = end;
        // Moisture only moves one way within a step, so the lowest point is at one end
        state.lowestMoisture = Math.min(state.lowestMoisture, Math.min(start, end));
    }

    /** The moisture the batch settles at if left in these conditions forever. Damp air never lets it get very dry. */
    public static double equilibriumMoisture(DryingConditions conditions) {
        return 7 + 4.5 * conditions.effectiveHumidity();
    }

    /** How fast the batch approaches equilibrium, per day. */
    public static double dryingRate(Species species, DryingConditions conditions) {
        double warmth = Math.clamp(0.2 + conditions.temperature(), 0.15, 1.4);
        double sun = conditions.inSun() ? 1 : NO_SUN_FACTOR;
        double air = 1.2 - 0.6 * conditions.effectiveHumidity();
        // Robusta cherries are smaller and dry a little faster
        double size = species == Species.ROBUSTA ? 1.1 : 1;
        return DRY_RATE * warmth * sun * air * size;
    }

    // Spoilage per day for each point of moisture above SPOIL_MOISTURE
    private static double spoilFactor(Species species, FruitGrade grade, DryingConditions conditions) {
        double warmth = Math.clamp(conditions.temperature(), 0.1, 1.5);
        double damp = 0.3 + conditions.effectiveHumidity();
        double hardiness = species == Species.ROBUSTA ? 0.8 : 1;
        // Damaged and overripe fruit goes off first
        double fruit = grade == FruitGrade.DEFECTIVE ? 1.5 : 1;
        // Rain spoils through the moisture it soaks in, not a rate of its own, so a shower does as much harm per day as
        // it did when drying was half as fast and a lot is still caught by rain for less time
        return SPOIL_RATE * warmth * damp * hardiness * fruit;
    }

    /**
     * The integral over {@code [0, days]} of {@code max(0, m(t) - line)}, where {@code m(t)} moves from
     * {@code start} towards {@code target} at {@code rate}. Since m(t) is monotonic it crosses the line at most once.
     */
    static double timeAbove(double line, double start, double target, double rate, double days) {
        double offset = start - target;
        double crossing = days;
        if (offset != 0 && (start - line) * (target - line) < 0) {
            crossing = Math.min(days, Math.log(offset / (line - target)) / rate);
        }
        return positivePart(line, target, offset, rate, 0, crossing) + positivePart(line, target, offset, rate, crossing, days);
    }

    private static double positivePart(double line, double target, double offset, double rate, double from, double to) {
        if (to <= from) {
            return 0;
        }
        double middle = target + offset * Math.exp(-rate * (from + to) / 2);
        if (middle <= line) {
            return 0;
        }
        return (target - line) * (to - from) + offset * (Math.exp(-rate * from) - Math.exp(-rate * to)) / rate;
    }

    public static DryingStatus status(DryingState state) {
        if (state.moisture > HULLABLE_MAX) return DryingStatus.DRYING;
        if (state.lowestMoisture < IDEAL_MIN) return DryingStatus.OVER_DRIED;
        if (state.moisture > IDEAL_MAX) return DryingStatus.UNDER_DRIED;
        return DryingStatus.DRIED;
    }

    /**
     * Judges the batch as it is now, starting from the quality score it had before drying. A batch taken off right at
     * {@link DryingStatus#DRIED} without spoiling keeps that score.
     */
    public static DriedResult evaluate(DryingState state, double startQuality) {
        EnumSet<DryingDefect> defects = EnumSet.noneOf(DryingDefect.class);
        double score = startQuality - state.spoilage;
        if (state.moisture > IDEAL_MAX) {
            defects.add(DryingDefect.UNDER_DRIED);
            score -= (state.moisture - IDEAL_MAX) * UNDER_DRIED_PENALTY;
        }
        if (state.lowestMoisture < IDEAL_MIN) {
            defects.add(DryingDefect.OVER_DRIED);
            score -= (IDEAL_MIN - state.lowestMoisture) * OVER_DRIED_PENALTY;
        }
        if (mouldy(state)) {
            defects.add(DryingDefect.MOULDY);
        }
        score = Math.clamp(score, 0, 100);
        FruitGrade grade = defects.contains(DryingDefect.MOULDY) ? FruitGrade.DEFECTIVE : FruitGrade.fromScore(score);
        return new DriedResult(score, grade, status(state), state.moisture, defects);
    }

    /** Judges cherries known only by their grade, from that grade's typical score. */
    public static DriedResult evaluate(DryingState state, FruitGrade source) {
        return evaluate(state, CoffeeBatch.startingQuality(source));
    }

    /** Stayed wet too long: the batch is graded defective whatever its score. */
    public static boolean mouldy(DryingState state) {
        return state.spoilage >= MOULDY_SPOILAGE;
    }

    /**
     * Ticks until the batch reaches {@link #IDEAL_MAX} if these conditions hold, for a "ready in about..." hint:
     * zero if it is already there, empty if it never will (rain on it, or air too damp).
     */
    public static OptionalLong ticksUntilDried(DryingState state, Species species, DryingConditions conditions) {
        if (state.moisture <= IDEAL_MAX) {
            return OptionalLong.of(0);
        }
        double target = equilibriumMoisture(conditions);
        if (conditions.wet() || target >= IDEAL_MAX) {
            return OptionalLong.empty();
        }
        double days = Math.log((state.moisture - target) / (IDEAL_MAX - target)) / dryingRate(species, conditions);
        return OptionalLong.of((long) Math.ceil(days * TICKS_PER_DAY));
    }
}
