package com.wally.coffee.sim.plant;

public enum PlantCondition {
    HEALTHY("healthy"),
    WILTING("wilting"),
    DISEASED("diseased");

    private final String name;

    PlantCondition(String name) {
        this.name = name;
    }

    public String id() {
        return this.name;
    }
}
