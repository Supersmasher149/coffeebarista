package com.wally.coffee.sim.plant;

// Temperatures are on Minecraft's biome scale (plains 0.8, jungle 0.95, desert 2.0)
public enum Species {
    ARABICA("arabica", 0.55F, 0.9F, true),
    ROBUSTA("robusta", 0.8F, 1.2F, false);

    private final String name;
    private final float minTemperature;
    private final float maxTemperature;
    private final boolean selfFertile;

    Species(String name, float minTemperature, float maxTemperature, boolean selfFertile) {
        this.name = name;
        this.minTemperature = minTemperature;
        this.maxTemperature = maxTemperature;
        this.selfFertile = selfFertile;
    }

    public float minTemperature() {
        return this.minTemperature;
    }

    public float maxTemperature() {
        return this.maxTemperature;
    }

    public boolean selfFertile() {
        return this.selfFertile;
    }

    public String id() {
        return this.name;
    }
}
