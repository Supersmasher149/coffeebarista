package com.wally.coffee.sim.plant;

import com.wally.coffee.sim.brew.Brewing;
import com.wally.coffee.sim.drying.Drying;
import com.wally.coffee.sim.plant.Growth.Climate;
import com.wally.coffee.sim.plant.Growth.Pollination;
import com.wally.coffee.sim.plant.Growth.SitePreference;
import com.wally.coffee.sim.plant.SpeciesTraits.Founder;
import com.wally.coffee.sim.roast.Roasting;

// A new species is one entry here (plus its items and plant block in the mod); see SpeciesTraits for what each number means
public enum Species {
    ARABICA(new SpeciesTraits("arabica", "AR",
            new Growth(new Climate(0.55F, 0.9F), new Pollination(true, 0.25F),
                    SitePreference.HEAT_SENSITIVE, SitePreference.ALTITUDE, SitePreference.SHADE),
            new Founder(5, 5, 7, 4, 4, 4),
            new Drying(62, 1, 1),
            new Roasting(1, 0, 0),
            new Brewing(1))),
    ROBUSTA(new SpeciesTraits("robusta", "RO",
            new Growth(new Climate(0.8F, 1.2F), new Pollination(false, 0.25F)),
            new Founder(5, 7, 4, 6, 6, 7),
            new Drying(58, 1.1, 0.8),
            new Roasting(0.92, -8, 4),
            new Brewing(1.08)));

    private final SpeciesTraits traits;

    Species(SpeciesTraits traits) {
        this.traits = traits;
    }

    public SpeciesTraits traits() {
        return this.traits;
    }

    public Genetics founderGenetics() {
        Founder f = this.traits.founder();
        return new Genetics(this, f.vigor(), f.yield(), f.quality(), f.droughtTolerance(), f.temperatureTolerance(),
                f.diseaseResistance(), 0);
    }

    public float minTemperature() {
        return this.traits.growth().climate().minTemperature();
    }

    public float maxTemperature() {
        return this.traits.growth().climate().maxTemperature();
    }

    public boolean selfFertile() {
        return this.traits.growth().pollination().selfFertile();
    }

    public boolean acceptsPollenFrom(Species donor) {
        return this == donor;
    }

    public String id() {
        return this.traits.id();
    }
}
