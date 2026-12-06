package com.wally.coffee.sim.plant;

import java.util.EnumSet;
import java.util.Set;

/**
 * How a species grows. Plain data with no dependencies, so it can later be read from JSON.
 *
 * @param climate     comfortable temperatures
 * @param pollination whether and how often it crosses
 * @param preferences sites it does well or badly in
 */
public record Growth(Climate climate, Pollination pollination, Set<SitePreference> preferences) {
    public Growth {
        if (climate == null || pollination == null || preferences == null) throw new IllegalArgumentException("missing part");
        preferences = preferences.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(preferences));
    }

    public Growth(Climate climate, Pollination pollination, SitePreference... preferences) {
        this(climate, pollination, preferences.length == 0 ? Set.of() : EnumSet.copyOf(Set.of(preferences)));
    }

    public boolean prefers(SitePreference preference) {
        return this.preferences.contains(preference);
    }

    /**
     * Temperatures are on Minecraft's biome scale (plains 0.8, jungle 0.95, desert 2.0).
     *
     * @param minTemperature coolest comfortable temperature
     * @param maxTemperature warmest comfortable temperature (above the coolest)
     */
    public record Climate(float minTemperature, float maxTemperature) {
        public Climate {
            if (!(minTemperature < maxTemperature)) {
                throw new IllegalArgumentException("minTemperature must be below maxTemperature");
            }
        }
    }

    /**
     * @param selfFertile whether a plant sets fruit without a partner (and so seldom crosses)
     * @param crossChance for a self-fertile species, the chance a nearby partner pollinates it (0 to 1)
     */
    public record Pollination(boolean selfFertile, float crossChance) {
        public Pollination {
            if (!(crossChance >= 0 && crossChance <= 1)) throw new IllegalArgumentException("crossChance not in 0..1");
        }
    }

    public enum SitePreference {
        /** Scorches in hot, direct sun. */
        HEAT_SENSITIVE,
        /** Earns a quality bonus at high altitude. */
        ALTITUDE,
        /** Earns a quality bonus when shaded. */
        SHADE
    }
}
