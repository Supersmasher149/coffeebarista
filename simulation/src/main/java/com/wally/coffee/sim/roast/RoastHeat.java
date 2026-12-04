package com.wally.coffee.sim.roast;

/**
 * Named heat settings. {@link RoastSimulator#tick} takes any heat from 0 to 1, so a block can also interpolate; these
 * are the steps a simple pan offers. Which fire gives which setting is the block's choice.
 */
public enum RoastHeat {
    OFF("off", 0),
    // Gentle: slow, and on wet beans it can stall into a baked roast
    LOW("low", 0.65),
    // The default: first crack after about a minute, with a forgiving window for each roast level
    MEDIUM("medium", 0.75),
    // Faster, with shorter windows, but still safe
    HIGH("high", 0.85),
    // Hot enough to scorch the beans within seconds
    SEARING("searing", 1.0);

    private final String name;
    private final double level;

    RoastHeat(String name, double level) {
        this.name = name;
        this.level = level;
    }

    public double level() {
        return this.level;
    }

    public String id() {
        return this.name;
    }
}
