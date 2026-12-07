package com.wally.coffee.explore.chart;

import java.util.List;
import java.util.Random;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.plant.Environment;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthSimulator;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.plant.Soil;

public final class GrowthLongRun implements Chart {
    private static final int TICKS = 600;
    private static final int SEEDS = 12;

    @Override
    public Stage stage() {
        return Stage.GROWTH;
    }

    @Override
    public String id() {
        return "growth-long-run";
    }

    @Override
    public String title() {
        return "Cherries picked over many harvests";
    }

    @Override
    public String caption() {
        return "Look for when the soil lines part: a first harvest is the same on any soil, so poor soil only costs a plant "
                + "once its nutrients run down. Each plant is picked the moment its cherries ripen, at its species' mid comfortable temperature, water nearby.";
    }

    @Override
    public String render() {
        StringBuilder sb = new StringBuilder("<div class=\"panels\">");
        double[] ticks = Reference.range(0, TICKS, 10);
        for (GrowthRuns.Case c : GrowthRuns.CASES) {
            float temperature = (c.species().minTemperature() + c.species().maxTemperature()) / 2;
            LineChart chart = new LineChart("Random ticks since planting", "Cherries picked so far").xRange(0, TICKS);
            for (Soil soil : Soil.values()) {
                double[] ys = cumulative(c, soil, temperature, ticks);
                chart.series(soil.name().charAt(0) + soil.name().substring(1).toLowerCase() + " soil", switch (soil) {
                    case POOR -> Palette.VERMILLION;
                    case NORMAL -> Palette.BLUE;
                    case RICH -> Palette.GREEN;
                }, false, ticks, ys);
            }
            sb.append("<div class=\"panel\"><h4>").append(c.name()).append("</h4>").append(chart.render()).append("</div>");
        }
        return sb.append("</div>").toString();
    }

    private static double[] cumulative(GrowthRuns.Case c, Soil soil, float temperature, double[] at) {
        double[] total = new double[at.length];
        Genetics genetics = c.species().founderGenetics();
        List<Genetics> partners = c.partner() ? List.of(genetics) : List.of();
        Environment env = new Environment(temperature, 0, true, false, soil, 15, false);
        for (int seed = 0; seed < SEEDS; seed++) {
            Random random = new Random(seed);
            PlantState state = new PlantState();
            int picked = 0;
            int next = 0;
            for (int t = 1; t <= TICKS; t++) {
                GrowthSimulator.step(genetics, state, env, () -> partners, random, false, 1.0);
                if (state.stage.harvestable()) {
                    picked += GrowthSimulator.harvest(genetics, state, random).map(h -> h.cherries()).orElse(0);
                }
                while (next < at.length && at[next] <= t) {
                    total[next++] += picked;
                }
            }
        }
        for (int i = 0; i < total.length; i++) {
            total[i] /= SEEDS;
        }
        return total;
    }
}
