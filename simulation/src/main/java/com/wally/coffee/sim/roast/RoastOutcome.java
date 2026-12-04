package com.wally.coffee.sim.roast;

/** The kind of roasted coffee a batch becomes. */
public enum RoastOutcome {
    LIGHT("light"),
    MEDIUM("medium"),
    DARK("dark"),
    // See the result's {@link RoastDefect} for why
    DEFECTIVE("defective");

    private final String name;

    RoastOutcome(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
