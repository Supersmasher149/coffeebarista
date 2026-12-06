package com.wally.coffee.sim.plant;

/**
 * Everything that sets one coffee species apart, so the simulations read these and never compare against a particular
 * species. Temperatures are on Minecraft's biome scale (plains 0.8, jungle 0.95, desert 2.0).
 *
 * @param id                      saved name, never changed once released
 * @param varietyPrefix           start of a variety code, such as {@code AR}
 * @param minTemperature          coolest comfortable temperature
 * @param maxTemperature          warmest comfortable temperature
 * @param selfFertile             whether a plant sets fruit without a partner (and so seldom crosses)
 * @param crossChance             for a self-fertile species, the chance a nearby partner pollinates it
 * @param heatStressSensitive     scorches in hot, direct sun
 * @param prefersAltitude         earns a quality bonus at high altitude
 * @param prefersShade            earns a quality bonus when shaded
 * @param founderGenetics         the founding stock's traits
 * @param dryingStartMoisture     moisture of fresh cherries, in percent
 * @param cherrySize              relative drying speed: smaller cherries dry faster
 * @param spoilHardiness          multiplier on spoilage while drying: below 1 resists it
 * @param roastHeatTransfer       multiplier on how fast beans take up heat in the pan
 * @param lightRoastQualityShift  quality points added to a light roast
 * @param darkRoastQualityShift   quality points added to a dark roast
 * @param solubility              multiplier on how readily the grounds dissolve
 */
public record SpeciesTraits(String id, String varietyPrefix, float minTemperature, float maxTemperature, boolean selfFertile,
        float crossChance, boolean heatStressSensitive, boolean prefersAltitude, boolean prefersShade, Founder founderGenetics,
        double dryingStartMoisture, double cherrySize, double spoilHardiness, double roastHeatTransfer,
        double lightRoastQualityShift, double darkRoastQualityShift, double solubility) {

    /** The trait scores (1 to 10) of a species' founding stock. */
    public record Founder(int vigor, int yield, int quality, int droughtTolerance, int temperatureTolerance, int diseaseResistance) {}
}
