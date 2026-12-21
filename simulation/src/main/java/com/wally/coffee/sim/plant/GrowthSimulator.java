package com.wally.coffee.sim.plant;

import com.wally.coffee.sim.plant.Growth.SitePreference;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import java.util.random.RandomGenerator;

// The growth rules. Nothing here reads or changes the world.
public final class GrowthSimulator {
    // Even a badly placed plant keeps growing at this fraction of full speed. With the health floor below, a neglected
    // plant takes three to four times as long as an ideal one: poor spots show mostly in smaller, worse crops
    private static final double MIN_RATE = 0.35;
    private static final int HIGH_ALTITUDE = 40;
    // Conditions this far short of ideal are what a plant can't shrug off: its stress builds instead of easing
    private static final double STRESSFUL_DEFICIT = 0.2;

    private GrowthSimulator() {}

    /** Advances a plant by one random tick. {@code partners} lists nearby pollen donors and is only asked for when needed. */
    public static void step(Genetics genetics, PlantState state, Environment env, Supplier<List<Genetics>> partners,
            RandomGenerator random, boolean diseaseEnabled, double speed) {
        updateWaterAndNutrients(genetics, state, env);
        double fit = fit(genetics, state, env);
        updateStressAndHealth(state, fit);
        updateDisease(genetics, state, env, random, diseaseEnabled);
        sample(genetics, state, env, fit);

        // The harvest window runs on time alone, so poor conditions don't stretch it
        double rate = speed;
        if (!state.stage.harvestable()) {
            rate *= (MIN_RATE + (1 - MIN_RATE) * fit)
                    * (0.7 + 0.3 * state.health / 100)
                    * (1 + (genetics.vigor() - 5) * 0.04)
                    * (highAltitude(genetics, env) ? 0.9 : 1);
        }
        advance(genetics, state, rate, partners, random);
    }

    private static void advance(Genetics genetics, PlantState state, double amount, Supplier<List<Genetics>> partners, RandomGenerator random) {
        state.progress += amount;
        // At most one stage per step, so that no stage is ever skipped
        if (state.progress < state.stage.duration() - 1.0E-6) {
            return;
        }
        if (state.stage == GrowthStage.OVERRIPE) {
            state.startFruitCycle();
            return;
        }
        if (state.stage == GrowthStage.FLOWERING) {
            pollinate(genetics, state, partners.get(), random);
        }
        state.stage = state.stage.next();
        state.progress = 0;
    }

    // While the fruit sets and fills, each step and each bone meal records how well the plant is doing, for the harvest
    private static void sample(Genetics genetics, PlantState state, Environment env, double fit) {
        if (state.stage == GrowthStage.FLOWERING || state.stage == GrowthStage.GREEN) {
            state.qualitySum += qualityScore(genetics, state, env, fit);
            state.fitSum += fit;
            state.samples++;
        }
    }

    /**
     * Bone meal feeds the plant and nudges it along, but never past ripeness. It counts as a look at the plant like a
     * random tick does, so fruit pushed along with bone meal is graded on where the plant stands.
     */
    public static void fertilize(Genetics genetics, PlantState state, Environment env, Supplier<List<Genetics>> partners,
            RandomGenerator random) {
        state.nutrients = Math.min(100, state.nutrients + 40);
        if (!state.stage.harvestable()) {
            sample(genetics, state, env, fit(genetics, state, env));
            advance(genetics, state, 1.5, partners, random);
        }
    }

    public static void water(PlantState state) {
        state.hydration = Math.min(100, state.hydration + 50);
    }

    public static void prune(PlantState state) {
        state.diseased = false;
        state.health = Math.max(PlantState.MIN_HEALTH, state.health - 10);
    }

    private static void pollinate(Genetics genetics, PlantState state, List<Genetics> partners, RandomGenerator random) {
        List<Genetics> donors = partners.stream().filter(p -> genetics.species().acceptsPollenFrom(p.species())).toList();
        boolean selfFertile = genetics.species().traits().growth().pollination().selfFertile();
        if (!donors.isEmpty() && (!selfFertile || random.nextFloat() < genetics.species().traits().growth().pollination().crossChance())) {
            state.pollen = Optional.of(donors.get(random.nextInt(donors.size())));
        } else {
            state.pollen = Optional.empty();
        }
        if (!donors.isEmpty()) {
            state.pollination = 1.0;
        } else {
            state.pollination = selfFertile ? 0.85 : 0.2;
        }
    }

    /** Picks the cherries and returns the plant to its productive mature stage, or empty if there is nothing ripe. */
    public static Optional<Harvest> harvest(Genetics genetics, PlantState state, RandomGenerator random) {
        if (!state.stage.harvestable()) {
            return Optional.empty();
        }
        double count = (2 + genetics.yield() * 0.6) * state.pollination
                * (0.5 + 0.5 * state.health / 100)
                * (0.4 + 0.6 * state.averageFit());
        double score = state.averageQuality();
        double defectChance = 0;
        if (state.stage == GrowthStage.OVERRIPE) {
            score -= 10 + 2 * state.progress;
            defectChance = Math.min(0.8, 0.15 + state.progress / GrowthStage.OVERRIPE.duration());
        }
        FruitGrade grade = random.nextDouble() < defectChance ? FruitGrade.DEFECTIVE : FruitGrade.fromScore(score);
        Genetics offspring = genetics.cross(state.pollen.orElse(genetics), random);
        state.startFruitCycle();
        return Optional.of(new Harvest(Math.max(1, (int) Math.round(count)), offspring, grade));
    }

    private static void updateWaterAndNutrients(Genetics genetics, PlantState state, Environment env) {
        double drain = 4 * (1 + Math.max(0, env.effectiveTemperature() - 0.8))
                * (env.shaded() ? 0.7 : 1)
                * (1 - (genetics.droughtTolerance() - 5) * 0.08);
        double supply = (env.waterNearby() ? 15 : 0) + (env.raining() ? 20 : 0);
        state.hydration = Math.clamp(state.hydration + supply - drain, 0, 100);

        double use = state.stage.harvestable() ? 0.2 : 1.0;
        state.nutrients = Math.clamp(state.nutrients + env.soil().nutrientRecovery() - use, 0, 100);
    }

    /** How well the current surroundings suit the plant, from 0 to 1. */
    public static double fit(Genetics genetics, PlantState state, Environment env) {
        return temperatureFit(genetics, env) * waterFit(state) * nutrientFit(state) * lightFit(genetics, env);
    }

    public static double temperatureFit(Genetics genetics, Environment env) {
        double outside = Math.max(degreesTooCold(genetics, env), degreesTooHot(genetics, env));
        return Math.clamp(1 - outside / 0.8, 0, 1);
    }

    // How far outside the plant's comfortable range it is on each side, negative when inside it
    private static double degreesTooCold(Genetics genetics, Environment env) {
        return genetics.species().traits().growth().climate().minTemperature() - temperatureMargin(genetics) - env.effectiveTemperature();
    }

    private static double degreesTooHot(Genetics genetics, Environment env) {
        double temperature = env.effectiveTemperature();
        return temperature - genetics.species().traits().growth().climate().maxTemperature() - temperatureMargin(genetics);
    }

    private static double temperatureMargin(Genetics genetics) {
        return (genetics.temperatureTolerance() - 5) * 0.03;
    }

    public static double waterFit(PlantState state) {
        return Math.min(1, state.hydration / 50);
    }

    public static double nutrientFit(PlantState state) {
        return Math.min(1, state.nutrients / 40);
    }

    public static double lightFit(Genetics genetics, Environment env) {
        double fit = brightnessFit(env);
        if (scorching(genetics, env)) {
            fit *= 0.7;
        }
        return fit;
    }

    private static double brightnessFit(Environment env) {
        return Math.clamp((env.light() - 5) / 7.0, 0, 1);
    }

    /**
     * What about the plant's spot (temperature and light, not water or nutrients) holds it well below ideal, or empty if
     * nothing does. Well below means short enough of ideal to build stress. Each factor that far short by itself is
     * named, and so is the worse of the two when only together they fall that short. The problems never call for
     * opposite remedies: a plant in the dark isn't also told to find shade, and one that shade can't save from the heat
     * is only too hot.
     */
    public static Set<SiteProblem> siteProblems(Genetics genetics, Environment env) {
        EnumSet<SiteProblem> problems = EnumSet.noneOf(SiteProblem.class);
        double brightness = brightnessFit(env);
        if (scorching(genetics, env) && 1 - brightness < STRESSFUL_DEFICIT) {
            // Shade cools as well, so what matters is whether the plant would still be too hot under it
            Environment shaded = new Environment(env.temperature(), env.altitude(), env.waterNearby(), env.raining(),
                    env.soil(), env.light(), true);
            boolean shadeHelps = 1 - temperatureFit(genetics, shaded) < STRESSFUL_DEFICIT;
            problems.add(shadeHelps ? SiteProblem.SCORCHING : SiteProblem.TOO_HOT);
            return problems;
        }
        double temperature = temperatureFit(genetics, env);
        if (1 - temperature * brightness < STRESSFUL_DEFICIT) {
            return problems;
        }
        if (temperature <= brightness || 1 - temperature >= STRESSFUL_DEFICIT) {
            problems.add(degreesTooHot(genetics, env) > degreesTooCold(genetics, env) ? SiteProblem.TOO_HOT : SiteProblem.TOO_COLD);
        }
        if (brightness <= temperature || 1 - brightness >= STRESSFUL_DEFICIT) {
            problems.add(SiteProblem.TOO_DARK);
        }
        return problems;
    }

    /** Whether a heat-sensitive plant is suffering in hot, direct sun (and would do better shaded). */
    public static boolean scorching(Genetics genetics, Environment env) {
        return genetics.species().traits().growth().prefers(SitePreference.HEAT_SENSITIVE) && !env.shaded() && env.temperature() > 0.9F;
    }

    private static void updateStressAndHealth(PlantState state, double fit) {
        double deficit = 1 - fit;
        state.stress = Math.clamp(state.stress + (deficit < STRESSFUL_DEFICIT ? -4 : deficit * 6), 0, 100);
        double change = state.diseased ? -3 : state.stress > 50 ? -2 : 1.5;
        state.health = Math.clamp(state.health + change, PlantState.MIN_HEALTH, 100);
    }

    private static void updateDisease(Genetics genetics, PlantState state, Environment env, RandomGenerator random, boolean enabled) {
        if (!enabled) {
            state.diseased = false;
            return;
        }
        if (state.stage == GrowthStage.SEED) {
            return;
        }
        if (state.diseased) {
            if (state.stress < 20 && random.nextDouble() < 0.03 + genetics.diseaseResistance() * 0.005) {
                state.diseased = false;
            }
            return;
        }
        double chance = 0.001;
        if (state.stress > 40) chance += 0.01;
        if (env.effectiveTemperature() > 0.85F && (env.raining() || env.waterNearby())) chance += 0.003;
        if (random.nextDouble() < chance * (1 - (genetics.diseaseResistance() - 1) / 12.0)) {
            state.diseased = true;
        }
    }

    private static double qualityScore(Genetics genetics, PlantState state, Environment env, double fit) {
        double score = 65 + (genetics.quality() - 5) * 5 + env.soil().qualityBonus();
        SpeciesTraits traits = genetics.species().traits();
        if (traits.growth().prefers(SitePreference.ALTITUDE) && env.altitude() >= HIGH_ALTITUDE) score += 12;
        if (traits.growth().prefers(SitePreference.SHADE) && env.shaded()) score += 5;
        return Math.clamp(score * fit * (state.health / 100), 0, 100);
    }

    private static boolean highAltitude(Genetics genetics, Environment env) {
        return genetics.species().traits().growth().prefers(SitePreference.ALTITUDE) && env.altitude() >= HIGH_ALTITUDE;
    }
}
