package com.wally.coffee.sim.plant;

public enum FruitGrade {
    DEFECTIVE("defective"),
    STANDARD("standard"),
    FINE("fine"),
    SPECIALTY("specialty");

    private final String name;

    FruitGrade(String name) {
        this.name = name;
    }

    public static FruitGrade fromScore(double score) {
        if (score < 25) return DEFECTIVE;
        if (score < 60) return STANDARD;
        if (score < 80) return FINE;
        return SPECIALTY;
    }

    public String id() {
        return this.name;
    }
}
