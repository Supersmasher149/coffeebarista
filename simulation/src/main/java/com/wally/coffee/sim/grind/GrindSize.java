package com.wally.coffee.sim.grind;

/**
 * How finely coffee is ground. Brewing extracts finer grounds faster, so each brewer has a size it suits: coarse for
 * steeping, medium for pour-over, fine for short, fast brews.
 */
public enum GrindSize {
    COARSE("coarse", 1000),
    MEDIUM("medium", 600),
    FINE("fine", 300);

    private final String name;
    private final int microns;

    GrindSize(String name, int microns) {
        this.name = name;
        this.microns = microns;
    }

    public String id() {
        return this.name;
    }

    /** The typical particle size this setting aims for, in micrometres. */
    public int microns() {
        return this.microns;
    }

    /** The next setting when a player turns the adjuster, wrapping round from fine to coarse. */
    public GrindSize next() {
        GrindSize[] sizes = values();
        return sizes[(this.ordinal() + 1) % sizes.length];
    }
}
