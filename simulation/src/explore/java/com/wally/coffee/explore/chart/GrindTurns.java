package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;

public final class GrindTurns implements Chart {
    static final double TOP = 4.5;

    @Override
    public Stage stage() {
        return Stage.GRINDING;
    }

    @Override
    public String id() {
        return "grind-turns";
    }

    @Override
    public String title() {
        return "Crank turns per load";
    }

    @Override
    public String caption() {
        return "Look for how many more turns light roasts and fine settings cost: each step should be felt, but a dark fine load should not be a chore.";
    }

    @Override
    public String render() {
        double[] development = Reference.range(0, TOP, 0.05);
        LineChart chart = new LineChart("Roast development (bands are the roast levels)", "Crank turns for one load").xRange(0, TOP);
        RoastBands.add(chart, false, TOP);
        for (GrindSize size : GrindSize.values()) {
            double[] turns = new double[development.length];
            for (int i = 0; i < turns.length; i++) {
                turns[i] = HandGrinder.turns(Reference.roasted(development[i]), size);
            }
            chart.series(size.id() + " (" + size.microns() + " µm)", colour(size), false, development, turns);
        }
        return chart.render();
    }

    static String colour(GrindSize size) {
        return switch (size) {
            case COARSE -> Palette.SKY;
            case MEDIUM -> Palette.ORANGE;
            case FINE -> Palette.VERMILLION;
        };
    }
}
