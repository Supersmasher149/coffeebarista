package com.wally.coffee.sim.roast;

/**
 * How a species' beans take the roast. Plain data with no dependencies, so it can later be read from JSON.
 *
 * @param heatTransfer      multiplier on how fast beans take up heat in the pan (above 0)
 * @param lightQualityShift quality points added to a light roast (may be negative)
 * @param darkQualityShift  quality points added to a dark roast (may be negative)
 */
public record Roasting(double heatTransfer, double lightQualityShift, double darkQualityShift) {
    public Roasting {
        if (!(heatTransfer > 0)) throw new IllegalArgumentException("heatTransfer must be positive: " + heatTransfer);
        if (!Double.isFinite(lightQualityShift)) throw new IllegalArgumentException("lightQualityShift: " + lightQualityShift);
        if (!Double.isFinite(darkQualityShift)) throw new IllegalArgumentException("darkQualityShift: " + darkQualityShift);
    }
}
