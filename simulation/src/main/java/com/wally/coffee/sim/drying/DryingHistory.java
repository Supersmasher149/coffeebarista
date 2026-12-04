package com.wally.coffee.sim.drying;

/**
 * The damage a batch picked up on the rack that its moisture alone can't tell. Dried coffee keeps this so a lot put back
 * on a rack carries on where it left off.
 *
 * @param lowestMoisture the driest the batch has been, in percent
 * @param spoilage       mould and over-fermentation, in quality points
 */
public record DryingHistory(double lowestMoisture, double spoilage) {
    public DryingHistory {
        if (!Double.isFinite(lowestMoisture) || lowestMoisture < 0 || lowestMoisture > 100) {
            throw new IllegalArgumentException("lowestMoisture must be from 0 to 100, was " + lowestMoisture);
        }
        if (!Double.isFinite(spoilage) || spoilage < 0) {
            throw new IllegalArgumentException("spoilage must not be negative, was " + spoilage);
        }
    }
}
