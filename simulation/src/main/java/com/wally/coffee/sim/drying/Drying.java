package com.wally.coffee.sim.drying;

/**
 * How a species' cherries behave on the drying rack. Plain data with no dependencies, so it can later be read from JSON.
 *
 * @param startMoisture  moisture of fresh cherries, in percent (above 0, up to 100)
 * @param cherrySize     relative drying speed: smaller cherries dry faster (above 0)
 * @param spoilHardiness multiplier on spoilage while drying: below 1 resists it (above 0)
 */
public record Drying(double startMoisture, double cherrySize, double spoilHardiness) {
    public Drying {
        if (!(startMoisture > 0 && startMoisture <= 100)) {
            throw new IllegalArgumentException("startMoisture must be in (0, 100]: " + startMoisture);
        }
        if (!(cherrySize > 0)) throw new IllegalArgumentException("cherrySize must be positive: " + cherrySize);
        if (!(spoilHardiness > 0)) throw new IllegalArgumentException("spoilHardiness must be positive: " + spoilHardiness);
    }
}
