package com.wally.coffee.sim.grind;

import java.util.Objects;

/**
 * How a batch was ground, as it travels on the batch into brewing.
 *
 * @param size        the setting the grinder was on
 * @param consistency how many of the grounds came out near that size, in percent. The rest are dust-like fines and
 *                    boulders, which brew unevenly. A hand grinder manages roughly 45 to 80.
 */
public record Grind(GrindSize size, double consistency) {
    public static final double MIN_CONSISTENCY = 0;
    public static final double MAX_CONSISTENCY = 100;

    public Grind {
        Objects.requireNonNull(size, "size");
        if (!(consistency >= MIN_CONSISTENCY && consistency <= MAX_CONSISTENCY)) {
            throw new IllegalArgumentException("consistency must be from 0 to 100, was " + consistency);
        }
    }
}
