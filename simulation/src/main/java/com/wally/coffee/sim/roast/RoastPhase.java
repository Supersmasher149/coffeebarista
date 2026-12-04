package com.wally.coffee.sim.roast;

/** What the beans are doing right now: the cues a pan shows and plays. */
public enum RoastPhase {
    // Still pale and steaming off water
    DRYING("drying"),
    // Yellow to tan, smelling of toast and bread
    BROWNING("browning"),
    // Popping: stopping in its first seconds is still underdeveloped, after that it gives a light roast
    FIRST_CRACK("first_crack"),
    // The popping has stopped: stopping now gives a medium roast
    DEVELOPING("developing"),
    // Quieter, faster snaps and oily beans: stopping now gives a dark roast
    SECOND_CRACK("second_crack"),
    // Heavy smoke: the batch is burnt
    SMOKING("smoking");

    private final String name;

    RoastPhase(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
