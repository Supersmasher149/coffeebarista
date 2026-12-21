package com.wally.coffee.sim.plant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class GrowthSimulatorTest {
    private static final Genetics ARABICA = Genetics.defaults(Species.ARABICA);
    private static final Genetics ROBUSTA = Genetics.defaults(Species.ROBUSTA);
    private static final Environment IDEAL = new Environment(0.8F, 0, true, false, Soil.RICH, 15, false);
    private static final Environment HARSH = new Environment(1.6F, 0, false, false, Soil.POOR, 9, false);

    private static int growUntil(Genetics genetics, PlantState state, Environment env, GrowthStage target, List<Genetics> partners) {
        Random random = new Random(1);
        for (int ticks = 1; ticks <= 2000; ticks++) {
            GrowthSimulator.step(genetics, state, env, () -> partners, random, false, 1);
            if (state.stage == target) {
                return ticks;
            }
        }
        throw new AssertionError("never reached " + target);
    }

    private static Harvest grow(Genetics genetics, Environment env, List<Genetics> partners) {
        PlantState state = new PlantState();
        growUntil(genetics, state, env, GrowthStage.RIPE, partners);
        return GrowthSimulator.harvest(genetics, state, new Random(2)).orElseThrow();
    }

    @Test
    void idealPlantRipensInAboutHalfAnHourThenReFruitsInAboutAQuarter() {
        // A random tick comes about every 68 seconds at the default randomTickSpeed
        PlantState state = new PlantState();
        assertEquals(28, growUntil(ARABICA, state, IDEAL, GrowthStage.RIPE, List.of()));
        GrowthSimulator.harvest(ARABICA, state, new Random(2)).orElseThrow();
        assertEquals(GrowthStage.MATURE, state.stage);
        assertEquals(12, growUntil(ARABICA, state, IDEAL, GrowthStage.RIPE, List.of()));
    }

    @Test
    void aPlantSavedWithMoreProgressThanItsStageNowTakesMovesOnOneStageAtATime() {
        // Saved under the older, longer stages, part way through juvenile
        PlantState state = new PlantState();
        state.stage = GrowthStage.JUVENILE;
        state.progress = 15;
        assertEquals(1, growUntil(ARABICA, state, IDEAL, GrowthStage.MATURE, List.of()));
        assertEquals(0, state.progress);
        assertEquals(GrowthStage.MATURE.duration() + GrowthStage.FLOWERING.duration() + GrowthStage.GREEN.duration(),
                growUntil(ARABICA, state, IDEAL, GrowthStage.RIPE, List.of()));
    }

    @Test
    void poorConditionsStillRipenButSlowerSmallerAndWorse() {
        int ideal = growUntil(ARABICA, new PlantState(), IDEAL, GrowthStage.RIPE, List.of());
        int harsh = growUntil(ARABICA, new PlantState(), HARSH, GrowthStage.RIPE, List.of());
        // Noticeably slower, but a badly placed plant still fruits within about four times as long
        assertTrue(harsh > ideal * 2 && harsh <= ideal * 4, "harsh took " + harsh);
        Harvest good = grow(ARABICA, IDEAL, List.of());
        Harvest bad = grow(ARABICA, HARSH, List.of());
        assertTrue(bad.cherries() >= 1 && bad.cherries() < good.cherries());
        assertTrue(bad.grade().compareTo(good.grade()) < 0, bad.grade() + " vs " + good.grade());
    }

    @Test
    void robustaNeedsAPartnerToFruitWell() {
        Environment env = new Environment(1.0F, 0, true, false, Soil.RICH, 15, false);
        int alone = grow(ROBUSTA, env, List.of()).cherries();
        int paired = grow(ROBUSTA, env, List.of(ROBUSTA)).cherries();
        int wrongSpecies = grow(ROBUSTA, env, List.of(ARABICA)).cherries();
        assertTrue(paired >= alone * 3, paired + " vs " + alone);
        assertEquals(alone, wrongSpecies);
    }

    @Test
    void unpickedCherriesOverripenThenDrop() {
        PlantState state = new PlantState();
        growUntil(ARABICA, state, IDEAL, GrowthStage.RIPE, List.of());
        assertEquals(12, growUntil(ARABICA, state, IDEAL, GrowthStage.OVERRIPE, List.of()));
        assertEquals(18, growUntil(ARABICA, state, IDEAL, GrowthStage.MATURE, List.of()));
        assertTrue(GrowthSimulator.harvest(ARABICA, state, new Random(2)).isEmpty());
    }

    @Test
    void boneMealDoesNotSkipGrading() {
        Environment awful = new Environment(1.8F, 0, false, false, Soil.POOR, 6, false);
        Random random = new Random(4);
        PlantState state = new PlantState();
        state.stage = GrowthStage.MATURE;
        while (!state.stage.harvestable()) {
            GrowthSimulator.fertilize(ARABICA, state, awful, List::of, random);
        }
        assertTrue(state.samples > 0);
        Harvest boneMealed = GrowthSimulator.harvest(ARABICA, state, new Random(2)).orElseThrow();
        Harvest ideal = grow(ARABICA, IDEAL, List.of());
        assertEquals(FruitGrade.DEFECTIVE, boneMealed.grade());
        assertTrue(boneMealed.cherries() < ideal.cherries(), boneMealed.cherries() + " vs " + ideal.cherries());
    }

    private static Environment site(double temperature, int light, boolean shaded) {
        return new Environment((float) temperature, 0, true, false, Soil.RICH, light, shaded);
    }

    @Test
    void siteProblemsNameTheFactorAndItsDirection() {
        assertEquals(Set.of(), GrowthSimulator.siteProblems(ARABICA, IDEAL));
        assertEquals(Set.of(SiteProblem.TOO_HOT), GrowthSimulator.siteProblems(ARABICA, site(1.6, 15, true)));
        assertEquals(Set.of(SiteProblem.TOO_COLD), GrowthSimulator.siteProblems(ARABICA, site(0.2, 15, false)));
        assertEquals(Set.of(SiteProblem.TOO_DARK), GrowthSimulator.siteProblems(ARABICA, site(0.8, 7, true)));
        assertEquals(Set.of(SiteProblem.TOO_COLD, SiteProblem.TOO_DARK), GrowthSimulator.siteProblems(ARABICA, site(0.2, 7, true)));
        // The same spot can be too hot for one species and right for another
        assertEquals(Set.of(), GrowthSimulator.siteProblems(ROBUSTA, site(1.2, 15, false)));
        assertEquals(Set.of(SiteProblem.TOO_COLD), GrowthSimulator.siteProblems(ROBUSTA, site(0.5, 15, false)));
        assertEquals(Set.of(SiteProblem.TOO_HOT), GrowthSimulator.siteProblems(ROBUSTA, site(2.0, 15, false)));
    }

    @Test
    void slightlyOffSitesAreLeftAloneUnlessTheyAddUp() {
        // Each of these costs less than a fifth alone, but not together; then the worse one is named
        Environment warm = site(1.3, 15, false);
        Environment dim = site(1.0, 11, false);
        assertEquals(Set.of(), GrowthSimulator.siteProblems(ROBUSTA, warm));
        assertEquals(Set.of(), GrowthSimulator.siteProblems(ROBUSTA, dim));
        assertEquals(Set.of(SiteProblem.TOO_DARK), GrowthSimulator.siteProblems(ROBUSTA, site(1.3, 11, false)));
    }

    @Test
    void siteProblemsNeverContradictOrRepeatEachOther() {
        // Shade is enough here
        assertEquals(Set.of(SiteProblem.SCORCHING), GrowthSimulator.siteProblems(ARABICA, site(1.0, 15, false)));
        // Shade wouldn't be enough, so only the heat is named
        assertEquals(Set.of(SiteProblem.TOO_HOT), GrowthSimulator.siteProblems(ARABICA, site(2.0, 15, false)));
        // Under a high cave roof nothing counts as shade, but more of it is not what a dark spot needs
        assertEquals(Set.of(SiteProblem.TOO_DARK), GrowthSimulator.siteProblems(ARABICA, site(0.95, 7, false)));
    }

    @Test
    void everySiteThatBuildsStressHasAProblemNamed() {
        for (Genetics genetics : List.of(ARABICA, ROBUSTA)) {
            for (int step = 0; step <= 40; step++) {
                for (int light = 0; light <= 15; light++) {
                    for (boolean shaded : new boolean[] { false, true }) {
                        Environment env = site(step * 0.05, light, shaded);
                        PlantState state = new PlantState();
                        state.hydration = 100;
                        state.nutrients = 100;
                        state.stress = 50;
                        GrowthSimulator.step(genetics, state, env, List::of, new Random(1), false, 1);
                        assertEquals(state.stress > 50, !GrowthSimulator.siteProblems(genetics, env).isEmpty(),
                                genetics.species() + " in " + env);
                    }
                }
            }
        }
    }

    @Test
    void offspringTraitsStayCloseToTheirParents() {
        Genetics low = new Genetics(Species.ARABICA, 1, 1, 1, 1, 1, 1, 0);
        Genetics high = new Genetics(Species.ARABICA, 10, 10, 10, 10, 10, 10, 3);
        Random random = new Random(3);
        for (int i = 0; i < 500; i++) {
            Genetics child = low.cross(high, random);
            assertTrue(List.of(1, 2, 9, 10).contains(child.vigor()), "vigor " + child.vigor());
            assertEquals(4, child.generation());
        }
    }

    @Test
    void pruningCuresDiseaseAndHealthNeverReachesZero() {
        PlantState state = new PlantState();
        state.diseased = true;
        state.health = PlantState.MIN_HEALTH;
        GrowthSimulator.prune(state);
        assertTrue(!state.diseased && state.health == PlantState.MIN_HEALTH);
    }
}
