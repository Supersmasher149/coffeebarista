package com.wally.coffee.sim.plant;

// Durations are in random ticks under ideal conditions, one about every 68 seconds at the default randomTickSpeed of 3:
// first ripe cherries after 28 (about 32 minutes, like wheat on good farmland), then a new crop every 12 (about 14
// minutes, between sweet berries and wheat). The harvest window (RIPE and OVERRIPE) runs on time alone.
public enum GrowthStage {
    SEED("seed", 2),
    SEEDLING("seedling", 6),
    JUVENILE("juvenile", 8),
    MATURE("mature", 2),
    FLOWERING("flowering", 3),
    GREEN("green", 7),
    RIPE("ripe", 12),
    OVERRIPE("overripe", 18);

    private final String name;
    private final int duration;

    GrowthStage(String name, int duration) {
        this.name = name;
        this.duration = duration;
    }

    public int duration() {
        return this.duration;
    }

    public boolean harvestable() {
        return this == RIPE || this == OVERRIPE;
    }

    // Mature plants and older produce pollen
    public boolean productive() {
        return this.ordinal() >= MATURE.ordinal();
    }

    // Overripe cherries drop and the plant starts a new fruit cycle
    public GrowthStage next() {
        return this == OVERRIPE ? MATURE : values()[this.ordinal() + 1];
    }

    public String id() {
        return this.name;
    }
}
