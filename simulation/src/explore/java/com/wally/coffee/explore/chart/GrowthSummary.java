package com.wally.coffee.explore.chart;

import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.Svg;
import com.wally.coffee.explore.plot.Table;
import com.wally.coffee.sim.plant.Soil;

public final class GrowthSummary implements Chart {
    private static final float PLAINS = 0.8F;

    @Override
    public Stage stage() {
        return Stage.GROWTH;
    }

    @Override
    public String id() {
        return "growth-summary";
    }

    @Override
    public String title() {
        return "Species at a glance";
    }

    @Override
    public String caption() {
        return "Look for the gap between Arabica and Robusta in plains (temperature 0.8), and for what a missing partner "
                + "costs Robusta, with water nearby.";
    }

    @Override
    public String render() {
        List<List<String>> rows = new ArrayList<>();
        for (GrowthRuns.Case c : GrowthRuns.CASES) {
            for (Soil soil : Soil.values()) {
                GrowthRuns.Result r = GrowthRuns.firstFruit(c.species(), c.partner(), soil, true, PLAINS);
                rows.add(List.of(c.name(), soil.name().toLowerCase(), Svg.label(r.ticks(), 1), Svg.label(r.yield(), 1)));
            }
        }
        return Table.render(List.of("Case (plains, water nearby)", "Soil", "Random ticks to first fruit", "Cherries per picking"), rows);
    }
}
