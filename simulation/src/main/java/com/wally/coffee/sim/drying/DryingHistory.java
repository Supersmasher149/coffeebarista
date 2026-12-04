package com.wally.coffee.sim.drying;

import java.util.Objects;
import java.util.OptionalDouble;

/**
 * What a batch's moisture alone can't tell about its time on the rack. Dried coffee keeps this so a lot put back on a
 * rack carries on where it left off.
 *
 * @param lowestMoisture the driest the batch has been, in percent
 * @param spoilage       mould and over-fermentation, in quality points
 * @param startQuality   the batch's quality score before it was first dried, which drying damage is taken from; empty
 *                       on coffee dried before this was kept, which was judged from its source grade
 */
public record DryingHistory(double lowestMoisture, double spoilage, OptionalDouble startQuality) {
    public DryingHistory {
        if (!Double.isFinite(lowestMoisture) || lowestMoisture < 0 || lowestMoisture > 100) {
            throw new IllegalArgumentException("lowestMoisture must be from 0 to 100, was " + lowestMoisture);
        }
        if (!Double.isFinite(spoilage) || spoilage < 0) {
            throw new IllegalArgumentException("spoilage must not be negative, was " + spoilage);
        }
        Objects.requireNonNull(startQuality, "startQuality");
        startQuality.ifPresent(quality -> {
            if (!(quality >= 0 && quality <= 100)) {
                throw new IllegalArgumentException("startQuality must be from 0 to 100, was " + quality);
            }
        });
    }

    public DryingHistory(double lowestMoisture, double spoilage, double startQuality) {
        this(lowestMoisture, spoilage, OptionalDouble.of(startQuality));
    }
}
