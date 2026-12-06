package com.wally.coffee.sim.plant;

import com.wally.coffee.sim.brew.Brewing;
import com.wally.coffee.sim.drying.Drying;
import com.wally.coffee.sim.roast.Roasting;

/**
 * Everything that sets one coffee species apart, so the simulations read these and never compare against a particular
 * species. Each production stage's numbers are a small record that lives with the simulation reading it
 * ({@link Growth} here, {@link Drying}, {@link Roasting}, {@link Brewing}); each checks its own ranges.
 *
 * <p>Direction: these are plain immutable records with JSON-friendly field names and no Minecraft or codec code, so a
 * later change can add codecs in the mod and load species from {@code data/coffeebarista/species/*.json}.
 *
 * <p>Package note: the stage records depend on nothing, so {@code plant} reading them adds no cycle of real code; the
 * stage simulators already read {@link Species} from {@code plant}.
 *
 * @param id            saved name, never changed once released
 * @param varietyPrefix start of a variety code, such as {@code AR}
 * @param growth        how the plant grows
 * @param founder       the founding stock's traits
 * @param drying        how the cherries dry
 * @param roasting      how the beans roast
 * @param brewing       how the grounds brew
 */
public record SpeciesTraits(String id, String varietyPrefix, Growth growth, Founder founder, Drying drying,
        Roasting roasting, Brewing brewing) {

    public SpeciesTraits {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id is required");
        if (varietyPrefix == null || varietyPrefix.isBlank()) throw new IllegalArgumentException("varietyPrefix is required");
        if (growth == null || founder == null || drying == null || roasting == null || brewing == null) {
            throw new IllegalArgumentException("every stage group is required");
        }
    }

    /** The trait scores (1 to 10) of a species' founding stock. */
    public record Founder(int vigor, int yield, int quality, int droughtTolerance, int temperatureTolerance, int diseaseResistance) {
        public Founder {
            for (int score : new int[] { vigor, yield, quality, droughtTolerance, temperatureTolerance, diseaseResistance }) {
                if (score < Genetics.MIN_TRAIT || score > Genetics.MAX_TRAIT) {
                    throw new IllegalArgumentException("trait score out of range: " + score);
                }
            }
        }
    }
}
