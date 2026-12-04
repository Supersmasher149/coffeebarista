package com.wally.coffee.sim.drying;

/**
 * What a drying batch is exposed to. Treated as constant over one {@link DryingSimulator#step} call.
 *
 * @param temperature biome temperature on Minecraft's scale (snowy plains 0.0, plains 0.8, jungle 0.95, desert 2.0)
 * @param humidity    0 (desert) to 1 (swamp); the biome's downfall is a fair source
 * @param sunlit      direct sun reaches the batch: daytime under open sky
 * @param raining     rain is falling where the batch stands
 * @param sheltered   a roof keeps the rain off the batch
 */
public record DryingConditions(float temperature, float humidity, boolean sunlit, boolean raining, boolean sheltered) {
    /** Rain is landing on the cherries. */
    public boolean wet() {
        return this.raining && !this.sheltered;
    }

    /** Rain fills the air with moisture even under a roof. */
    public double effectiveHumidity() {
        double humidity = Math.clamp(this.humidity, 0, 1);
        return this.raining ? Math.max(humidity, 0.85) : humidity;
    }

    /** No direct sun gets through rain clouds. */
    public boolean inSun() {
        return this.sunlit && !this.raining;
    }
}
