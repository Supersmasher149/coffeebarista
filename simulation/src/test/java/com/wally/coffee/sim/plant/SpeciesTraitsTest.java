package com.wally.coffee.sim.plant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import com.wally.coffee.sim.brew.Brewing;
import com.wally.coffee.sim.drying.Drying;
import com.wally.coffee.sim.roast.Roasting;
import org.junit.jupiter.api.Test;

class SpeciesTraitsTest {
    @Test
    void everySpeciesHasCompleteTraits() {
        Set<String> ids = new HashSet<>();
        Set<String> prefixes = new HashSet<>();
        for (Species species : Species.values()) {
            SpeciesTraits t = species.traits();
            String name = species.name();
            assertTrue(t.id() != null && !t.id().isBlank(), name + " id");
            assertTrue(ids.add(t.id()), name + " id is unique");
            assertTrue(t.varietyPrefix() != null && t.varietyPrefix().length() == 2, name + " variety prefix");
            assertTrue(prefixes.add(t.varietyPrefix()), name + " variety prefix is unique");
            assertTrue(t.growth().climate().minTemperature() < t.growth().climate().maxTemperature(), name + " temperature range");
            assertTrue(t.growth().pollination().crossChance() >= 0 && t.growth().pollination().crossChance() <= 1, name + " cross chance");
            assertTrue(t.drying().startMoisture() > 0 && t.drying().startMoisture() <= 100, name + " starting moisture");
            assertTrue(t.drying().cherrySize() > 0, name + " cherry size");
            assertTrue(t.drying().spoilHardiness() > 0, name + " spoil hardiness");
            assertTrue(t.roasting().heatTransfer() > 0, name + " roast heat transfer");
            assertTrue(t.brewing().solubility() > 0, name + " solubility");

            Genetics founder = species.founderGenetics();
            assertEquals(species, founder.species(), name + " founder species");
            assertEquals(0, founder.generation(), name + " founder generation");
            for (int trait : new int[] { founder.vigor(), founder.yield(), founder.quality(), founder.droughtTolerance(),
                    founder.temperatureTolerance(), founder.diseaseResistance() }) {
                assertTrue(trait >= Genetics.MIN_TRAIT && trait <= Genetics.MAX_TRAIT, name + " founder trait in range");
            }
            assertEquals(founder, Genetics.defaults(species), name + " defaults are the founders");
            assertTrue(founder.varietyCode().startsWith(t.varietyPrefix() + "-"), name + " variety code");
        }
    }

    @Test
    void groupsRejectOutOfRangeValues() {
        assertThrows(IllegalArgumentException.class, () -> new Drying(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Drying(101, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Drying(60, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Roasting(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Brewing(-1));
        assertThrows(IllegalArgumentException.class, () -> new Growth.Climate(1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Growth.Pollination(true, 1.5F));
        assertThrows(IllegalArgumentException.class, () -> new SpeciesTraits.Founder(0, 5, 5, 5, 5, 5));
    }

    @Test
    void sitePreferencesAreUnchanged() {
        Growth arabica = Species.ARABICA.traits().growth();
        assertTrue(arabica.prefers(Growth.SitePreference.HEAT_SENSITIVE) && arabica.prefers(Growth.SitePreference.ALTITUDE)
                && arabica.prefers(Growth.SitePreference.SHADE));
        assertTrue(Species.ROBUSTA.traits().growth().preferences().isEmpty());
    }

    @Test
    void savedNamesAreUnchanged() {
        assertEquals("arabica", Species.ARABICA.id());
        assertEquals("robusta", Species.ROBUSTA.id());
    }
}
