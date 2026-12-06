package com.wally.coffee.sim.brew;

/**
 * How a species' grounds brew. Plain data with no dependencies, so it can later be read from JSON.
 *
 * @param solubility multiplier on how readily the grounds dissolve (above 0)
 */
public record Brewing(double solubility) {
    public Brewing {
        if (!(solubility > 0)) throw new IllegalArgumentException("solubility must be positive: " + solubility);
    }
}
