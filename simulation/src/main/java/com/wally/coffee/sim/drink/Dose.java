package com.wally.coffee.sim.drink;

import java.util.Objects;

/**
 * One feeling a cup gives.
 *
 * @param feeling what the drinker feels
 * @param seconds for how long, in seconds; at least 1
 * @param level   how strongly, from 1 (like a level I potion effect) upwards
 */
public record Dose(Feeling feeling, int seconds, int level) {
    public Dose {
        Objects.requireNonNull(feeling, "feeling");
        if (seconds < 1) {
            throw new IllegalArgumentException("seconds must be at least 1, was " + seconds);
        }
        if (level < 1) {
            throw new IllegalArgumentException("level must be at least 1, was " + level);
        }
    }
}
