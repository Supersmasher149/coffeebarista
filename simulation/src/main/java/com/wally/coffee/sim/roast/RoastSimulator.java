package com.wally.coffee.sim.roast;

import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

/**
 * The roasting rules for a manual pan. Heat warms the beans toward the pan's temperature; water boils off first and
 * holds them back. Once the beans reach first crack they start developing, faster the hotter they are, and how far
 * they develop decides light, medium or dark. Taking them off too early, leaving them too long, or using far too much or
 * too little heat gives a defective batch.
 *
 * <p>Nothing here reads or changes the world, and nothing is random: the same beans and heat always give the same
 * roast. A pan calls {@link #tick} once per game tick while it holds beans, then {@link #finish} when the beans come
 * off. {@link #finish} doesn't change the state, so it can also preview the result.
 */
public final class RoastSimulator {
    public static final int TICKS_PER_SECOND = 20;
    public static final double SECONDS_PER_TICK = 1.0 / TICKS_PER_SECOND;

    public static final double AMBIENT = 20;
    // The pan's temperature at full heat
    public static final double MAX_PAN_TEMPERATURE = 300;
    // Fraction of the pan-to-bean temperature gap closed per second
    private static final double HEAT_TRANSFER = 0.045;
    // Robusta is denser and heats more slowly
    private static final double ROBUSTA_HEAT_TRANSFER = 0.92;

    // Water only boils off above this
    private static final double BOILING = 100;
    // Percent of moisture lost per second for each degree above boiling
    private static final double EVAPORATION = 0.0045;
    // Degrees the beans lose for each percent of water boiled off
    private static final double EVAPORATION_COOLING = 6;
    // Roasted beans keep this much water
    public static final double DRY_MOISTURE = 1.5;

    public static final double BROWNING_TEMPERATURE = 150;
    public static final double FIRST_CRACK_TEMPERATURE = 196;

    // Development per second at the reference temperature, doubling for every DEVELOPMENT_DOUBLING degrees hotter
    private static final double DEVELOPMENT_RATE = 0.05;
    private static final double DEVELOPMENT_REFERENCE = 205;
    private static final double DEVELOPMENT_DOUBLING = 25;
    // Development fades out as cooling beans drop through this range, so beans off the heat stop roasting
    private static final double DEVELOPMENT_FLOOR = 175;
    private static final double DEVELOPMENT_FADE = 20;

    // Development levels: below LIGHT the beans are underdeveloped
    public static final double LIGHT_DEVELOPMENT = 0.3;
    public static final double MEDIUM_DEVELOPMENT = 1.0;
    public static final double DARK_DEVELOPMENT = 2.75;
    public static final double BURNT_DEVELOPMENT = 4.25;

    // Pan temperatures above this scorch the beans, adding the excess every second
    private static final double SCORCH_PAN_TEMPERATURE = 265;
    public static final double SCORCH_LIMIT = 250;
    // Browning longer than this costs quality; longer than BAKED_SECONDS bakes the beans
    private static final double SLOW_BROWNING_SECONDS = 50;
    public static final double BAKED_SECONDS = 80;
    // Reaching first crack sooner than this costs quality: the outside runs ahead of the inside
    private static final double RUSHED_CRACK_SECONDS = 40;
    // Green coffee in this moisture range roasts evenly
    private static final double MIN_GOOD_MOISTURE = 9;
    private static final double MAX_GOOD_MOISTURE = 12;
    // Highest quality a defective batch can have
    private static final double DEFECTIVE_QUALITY = 15;

    private RoastSimulator() {}

    /** Advances a roast by one game tick at {@code heat}, from 0 (off) to 1 (full); see {@link RoastHeat}. */
    public static void tick(RoastInput beans, RoastState state, double heat) {
        double pan = panTemperature(heat);
        double dt = SECONDS_PER_TICK;
        double transfer = HEAT_TRANSFER * (beans.species() == Species.ROBUSTA ? ROBUSTA_HEAT_TRANSFER : 1);
        double warming = transfer * (pan - state.beanTemperature) * dt;

        if (state.beanTemperature > BOILING && state.moisture > DRY_MOISTURE) {
            double lost = Math.min(EVAPORATION * (state.beanTemperature - BOILING) * dt, state.moisture - DRY_MOISTURE);
            state.moisture -= lost;
            warming -= EVAPORATION_COOLING * lost;
        }
        state.beanTemperature += warming;
        state.ticks++;

        if (pan > SCORCH_PAN_TEMPERATURE) {
            state.scorch += (pan - SCORCH_PAN_TEMPERATURE) * dt;
        }
        if (!state.cracked()) {
            if (state.beanTemperature >= FIRST_CRACK_TEMPERATURE) {
                state.firstCrackTick = state.ticks;
            } else if (state.beanTemperature >= BROWNING_TEMPERATURE) {
                state.browningTicks++;
            }
        }
        if (state.cracked() && state.beanTemperature > DEVELOPMENT_FLOOR) {
            double fade = Math.min(1, (state.beanTemperature - DEVELOPMENT_FLOOR) / DEVELOPMENT_FADE);
            state.development += DEVELOPMENT_RATE * fade
                    * Math.exp((state.beanTemperature - DEVELOPMENT_REFERENCE) * (Math.log(2) / DEVELOPMENT_DOUBLING)) * dt;
        }
    }

    /** Advances a roast by several ticks at a steady heat, for callers that don't step every tick. */
    public static void advance(RoastInput beans, RoastState state, double heat, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick(beans, state, heat);
        }
    }

    public static double panTemperature(double heat) {
        return AMBIENT + Math.clamp(heat, 0, 1) * (MAX_PAN_TEMPERATURE - AMBIENT);
    }

    /** The roast the beans would give if they came off the heat now. Doesn't change {@code state}. */
    public static RoastResult finish(RoastInput beans, RoastState state) {
        RoastDefect defect = defect(state);
        RoastOutcome outcome = defect != RoastDefect.NONE ? RoastOutcome.DEFECTIVE
                : state.development < MEDIUM_DEVELOPMENT ? RoastOutcome.LIGHT
                : state.development < DARK_DEVELOPMENT ? RoastOutcome.MEDIUM
                : RoastOutcome.DARK;
        double quality = quality(beans, state, outcome);
        if (defect != RoastDefect.NONE) {
            quality = Math.min(quality, DEFECTIVE_QUALITY);
        }
        return new RoastResult(outcome, defect, quality, state.development, state.moisture, state.seconds());
    }

    private static RoastDefect defect(RoastState state) {
        if (state.development >= BURNT_DEVELOPMENT) return RoastDefect.BURNT;
        if (state.scorch >= SCORCH_LIMIT) return RoastDefect.SCORCHED;
        if (browningSeconds(state) >= BAKED_SECONDS) return RoastDefect.BAKED;
        if (state.development < LIGHT_DEVELOPMENT) return RoastDefect.UNDERDEVELOPED;
        return RoastDefect.NONE;
    }

    private static double quality(RoastInput beans, RoastState state, RoastOutcome outcome) {
        // Light roasts show the bean as it is, good or bad; dark roasts mask both
        double spread = switch (outcome) {
            case LIGHT -> 1.15;
            case DARK -> 0.7;
            default -> 1.0;
        };
        double score = 50 + (gradeQuality(beans.grade()) - 50) * spread;

        // Robusta turns harsh when light and suits a dark roast
        if (beans.species() == Species.ROBUSTA) {
            if (outcome == RoastOutcome.LIGHT) score -= 8;
            if (outcome == RoastOutcome.DARK) score += 4;
        }

        double moistureError = Math.max(MIN_GOOD_MOISTURE - beans.moisture(), beans.moisture() - MAX_GOOD_MOISTURE);
        score -= Math.min(25, 4 * Math.max(0, moistureError));

        score -= 15 * Math.min(1, state.scorch / SCORCH_LIMIT);
        double browning = browningSeconds(state);
        if (browning > SLOW_BROWNING_SECONDS) {
            score -= 15 * Math.min(1, (browning - SLOW_BROWNING_SECONDS) / (BAKED_SECONDS - SLOW_BROWNING_SECONDS));
        }
        if (state.cracked()) {
            double crackSeconds = state.firstCrackTick * SECONDS_PER_TICK;
            score -= 0.6 * Math.max(0, RUSHED_CRACK_SECONDS - crackSeconds);
        }
        return Math.clamp(score, 0, 100);
    }

    private static double browningSeconds(RoastState state) {
        return state.browningTicks * SECONDS_PER_TICK;
    }

    // The middle of each grade's score range
    private static double gradeQuality(FruitGrade grade) {
        return switch (grade) {
            case DEFECTIVE -> 12;
            case STANDARD -> 42;
            case FINE -> 70;
            case SPECIALTY -> 90;
        };
    }
}
