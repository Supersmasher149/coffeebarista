package com.wally.coffee.sim.plant;

import java.util.Optional;

// The changing condition of one plant. Hydration, nutrients, stress and health run from 0 to 100.
public final class PlantState {
    public static final double MIN_HEALTH = 10;

    public GrowthStage stage = GrowthStage.SEED;
    public double progress;
    public double hydration = 70;
    public double nutrients = 80;
    public double stress;
    public double health = 100;
    public boolean diseased;
    // Fraction of flowers that set fruit, decided when flowering ends
    public double pollination;
    public Optional<Genetics> pollen = Optional.empty();
    // Running totals over the current fruit cycle
    public double qualitySum;
    public double fitSum;
    public int samples;

    public PlantCondition condition() {
        if (this.diseased) return PlantCondition.DISEASED;
        if (this.hydration < 25 || this.stress > 60) return PlantCondition.WILTING;
        return PlantCondition.HEALTHY;
    }

    // Every way through FLOWERING and GREEN samples, so the defaults only cover plants saved before that was true
    public double averageQuality() {
        return this.samples == 0 ? 50 : this.qualitySum / this.samples;
    }

    public double averageFit() {
        return this.samples == 0 ? 1 : this.fitSum / this.samples;
    }

    public void startFruitCycle() {
        this.stage = GrowthStage.MATURE;
        this.progress = 0;
        this.pollination = 0;
        this.pollen = Optional.empty();
        this.qualitySum = 0;
        this.fitSum = 0;
        this.samples = 0;
    }
}
