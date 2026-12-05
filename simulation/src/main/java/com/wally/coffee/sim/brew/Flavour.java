package com.wally.coffee.sim.brew;

/**
 * What a cup tastes like, from how much of the dose it extracted and how strong it is. Under-extraction tastes sour,
 * over-extraction bitter; a cup with the right yield but too little or too much coffee in it tastes weak or strong.
 */
public enum Flavour {
    SOUR("sour"),
    BALANCED("balanced"),
    BITTER("bitter"),
    WEAK("weak"),
    STRONG("strong");

    private final String name;

    Flavour(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
