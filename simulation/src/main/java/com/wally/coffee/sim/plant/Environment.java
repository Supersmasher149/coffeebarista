package com.wally.coffee.sim.plant;

/**
 * A plant's surroundings at one moment.
 *
 * @param temperature biome temperature, already adjusted for height
 * @param altitude    blocks above sea level, negative below it
 * @param light       raw light level, 0 to 15
 * @param shaded      whether something overhead blocks direct sun
 */
public record Environment(float temperature, int altitude, boolean waterNearby, boolean raining, Soil soil, int light, boolean shaded) {
    public float effectiveTemperature() {
        return this.shaded ? this.temperature - 0.1F : this.temperature;
    }
}
