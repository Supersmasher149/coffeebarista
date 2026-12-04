package com.wally.coffee.sim.plant;

// Durations are in random ticks under ideal conditions
public enum GrowthStage {
    SEED("seed", 4),
    SEEDLING("seedling", 12),
    JUVENILE("juvenile", 19),
    MATURE("mature", 3),
    FLOWERING("flowering", 4),
    GREEN("green", 11),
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
