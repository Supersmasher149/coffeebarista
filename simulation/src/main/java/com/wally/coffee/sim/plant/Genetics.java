package com.wally.coffee.sim.plant;

import java.util.random.RandomGenerator;

// Inherited traits, each from 1 to 10 with 5 as average. Equal genetics compare equal, so identical seeds stack.
public record Genetics(Species species, int vigor, int yield, int quality, int droughtTolerance, int temperatureTolerance,
        int diseaseResistance, int generation) {
    public static final int MIN_TRAIT = 1;
    public static final int MAX_TRAIT = 10;
    private static final float MUTATION_CHANCE = 0.1F;

    // The founding stock of each species
    public static Genetics defaults(Species species) {
        return switch (species) {
            case ARABICA -> new Genetics(species, 5, 5, 7, 4, 4, 4, 0);
            case ROBUSTA -> new Genetics(species, 5, 7, 4, 6, 6, 7, 0);
        };
    }

    // Offspring take each trait from either parent, with an occasional one-point mutation
    public Genetics cross(Genetics pollen, RandomGenerator random) {
        return new Genetics(this.species,
                inherit(this.vigor, pollen.vigor, random),
                inherit(this.yield, pollen.yield, random),
                inherit(this.quality, pollen.quality, random),
                inherit(this.droughtTolerance, pollen.droughtTolerance, random),
                inherit(this.temperatureTolerance, pollen.temperatureTolerance, random),
                inherit(this.diseaseResistance, pollen.diseaseResistance, random),
                Math.max(this.generation, pollen.generation) + 1);
    }

    private static int inherit(int seedParent, int pollenParent, RandomGenerator random) {
        int trait = random.nextBoolean() ? seedParent : pollenParent;
        if (random.nextFloat() < MUTATION_CHANCE) {
            trait += random.nextBoolean() ? 1 : -1;
        }
        return Math.clamp(trait, MIN_TRAIT, MAX_TRAIT);
    }

    // A short identifier shared by all plants with the same traits
    public String varietyCode() {
        int packed = this.species.ordinal();
        for (int trait : new int[] { this.vigor, this.yield, this.quality, this.droughtTolerance, this.temperatureTolerance, this.diseaseResistance }) {
            packed = packed * MAX_TRAIT + trait - MIN_TRAIT;
        }
        String code = "000000" + Integer.toString(packed, 36).toUpperCase(java.util.Locale.ROOT);
        return (this.species == Species.ARABICA ? "AR-" : "RO-") + code.substring(code.length() - 5);
    }
}
