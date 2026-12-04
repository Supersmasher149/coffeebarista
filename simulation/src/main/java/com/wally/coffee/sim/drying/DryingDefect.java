package com.wally.coffee.sim.drying;

public enum DryingDefect {
    UNDER_DRIED("under_dried"),
    OVER_DRIED("over_dried"),
    /** Stayed wet too long: the batch is graded defective whatever its source. */
    MOULDY("mouldy");

    private final String name;

    DryingDefect(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
