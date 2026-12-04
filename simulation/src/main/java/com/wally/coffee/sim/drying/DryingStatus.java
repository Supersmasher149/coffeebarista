package com.wally.coffee.sim.drying;

/** A one-word summary of a batch for tooltips and hulling. Only {@link #DRIED} keeps the full quality. */
public enum DryingStatus {
    /** Too wet to hull. */
    DRYING("drying", false),
    /** Can be hulled, but the leftover moisture costs quality. Leave it longer. */
    UNDER_DRIED("under_dried", true),
    /** In the ideal window. Take it off the rack now. */
    DRIED("dried", true),
    /** Went below the ideal window at some point: brittle, faded beans. */
    OVER_DRIED("over_dried", true);

    private final String name;
    private final boolean hullable;

    DryingStatus(String name, boolean hullable) {
        this.name = name;
        this.hullable = hullable;
    }

    public boolean hullable() {
        return this.hullable;
    }

    public String id() {
        return this.name;
    }
}
