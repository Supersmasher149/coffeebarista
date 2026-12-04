package com.wally.coffee.sim.roast;

/** Why a roast failed, or {@link #NONE}. */
public enum RoastDefect {
    NONE("none"),
    // Taken off before the beans finished first crack's light stage: grassy and sour
    UNDERDEVELOPED("underdeveloped"),
    // The heat was too low, so the beans browned for too long without cracking: flat and papery
    BAKED("baked"),
    // The heat was far too high: burnt outside, raw inside
    SCORCHED("scorched"),
    // Left on long past dark: charcoal and ash
    BURNT("burnt");

    private final String name;

    RoastDefect(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
