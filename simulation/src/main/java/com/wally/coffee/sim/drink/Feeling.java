package com.wally.coffee.sim.drink;

/**
 * How a cup of coffee makes its drinker feel for a while. The mod maps each to a game effect; the simulation only says
 * which, how long and how strongly.
 */
public enum Feeling {
    /** Awake and quick on your feet. */
    ENERGY("energy", true),
    /** Sharp and quick with your hands. */
    FOCUS("focus", true),
    /** Hungry again: a sour cup or a defective roast sits badly on the stomach. */
    QUEASY("queasy", false),
    /** Shaky hands from a harsh, bitter cup. */
    JITTERS("jitters", false),
    /** Let down: a weak, watery cup leaves you slower than before. */
    SLUGGISH("sluggish", false);

    private final String name;
    private final boolean good;

    Feeling(String name, boolean good) {
        this.name = name;
        this.good = good;
    }

    public String id() {
        return this.name;
    }

    /** Whether the drinker would want to feel this. */
    public boolean good() {
        return this.good;
    }
}
