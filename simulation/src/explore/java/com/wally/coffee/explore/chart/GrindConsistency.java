package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;

public final class GrindConsistency implements Chart {
    @Override
    public Stage stage() {
        return Stage.GRINDING;
    }

    @Override
    public String id() {
        return "grind-consistency";
    }

    @Override
    public String title() {
        return "Grind consistency";
    }

    @Override
    public String caption() {
        return "Look for where consistency drops as dark roasts shatter, most at the fine setting, "
                + "and for the sag at the left where under-roasted beans tear.";
    }

    @Override
    public String render() {
        double[] development = Reference.range(0, GrindTurns.TOP, 0.05);
        LineChart chart = new LineChart("Roast development (bands are the roast levels)", "Consistency (% of grounds near the set size)")
                .xRange(0, GrindTurns.TOP).yRange(0, 100);
        RoastBands.add(chart, false, GrindTurns.TOP);
        for (GrindSize size : GrindSize.values()) {
            double[] consistency = new double[development.length];
            for (int i = 0; i < consistency.length; i++) {
                consistency[i] = HandGrinder.grind(Reference.roasted(development[i]).roast().orElseThrow(), size).consistency();
            }
            chart.series(size.id(), GrindTurns.colour(size), false, development, consistency);
        }
        return chart.render();
    }
}
