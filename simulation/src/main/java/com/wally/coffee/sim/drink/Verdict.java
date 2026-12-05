package com.wally.coffee.sim.drink;

/** What a drinker makes of a cup, which decides whether it helps or hinders. */
public enum Verdict {
    /** Sour, bitter, weak or from a defective roast: a mild penalty and no lift. */
    BAD("bad"),
    /** A plain cup that did its job: a small lift. */
    ORDINARY("ordinary"),
    /** A balanced cup of fine coffee or better: a stronger, longer lift. */
    GREAT("great");

    private final String name;

    Verdict(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
