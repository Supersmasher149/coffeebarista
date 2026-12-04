package com.wally.coffee.sim.plant;

public enum Soil {
    POOR(0.3, -10),
    NORMAL(0.7, 0),
    RICH(1.2, 8);

    private final double nutrientRecovery;
    private final int qualityBonus;

    Soil(double nutrientRecovery, int qualityBonus) {
        this.nutrientRecovery = nutrientRecovery;
        this.qualityBonus = qualityBonus;
    }

    public double nutrientRecovery() {
        return this.nutrientRecovery;
    }

    public int qualityBonus() {
        return this.qualityBonus;
    }
}
