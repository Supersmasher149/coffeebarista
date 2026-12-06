package com.wally.coffee.sim.plant;

import com.wally.coffee.sim.plant.SpeciesTraits.Founder;

// A new species is one entry here (plus its items and plant block in the mod); see SpeciesTraits for what each number means
public enum Species {
    ARABICA(new SpeciesTraits("arabica", "AR", 0.55F, 0.9F, true, 0.25F, true, true, true,
            new Founder(5, 5, 7, 4, 4, 4), 62, 1, 1, 1, 0, 0, 1)),
    ROBUSTA(new SpeciesTraits("robusta", "RO", 0.8F, 1.2F, false, 0.25F, false, false, false,
            new Founder(5, 7, 4, 6, 6, 7), 58, 1.1, 0.8, 0.92, -8, 4, 1.08));

    private final SpeciesTraits traits;

    Species(SpeciesTraits traits) {
        this.traits = traits;
    }

    public SpeciesTraits traits() {
        return this.traits;
    }

    public Genetics founderGenetics() {
        Founder f = this.traits.founderGenetics();
        return new Genetics(this, f.vigor(), f.yield(), f.quality(), f.droughtTolerance(), f.temperatureTolerance(),
                f.diseaseResistance(), 0);
    }

    public float minTemperature() {
        return this.traits.minTemperature();
    }

    public float maxTemperature() {
        return this.traits.maxTemperature();
    }

    public boolean selfFertile() {
        return this.traits.selfFertile();
    }

    public String id() {
        return this.traits.id();
    }
}
