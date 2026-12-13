package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;

public final class GrowthTime implements Chart {
    @Override
    public Stage stage() {
        return Stage.GROWTH;
    }

    @Override
    public String id() {
        return "growth-time";
    }

    @Override
    public String title() {
        return "Random ticks to first fruit";
    }

    @Override
    public String caption() {
        return "Look for a flat valley inside the green comfortable band that rises steeply outside it, "
                + "and for dashed (no water) lines sitting well above solid ones; the line is capped at " + (int) GrowthPanels.TICKS_CAP + " ticks.";
    }

    @Override
    public String render() {
        return GrowthPanels.render("Random ticks from seed to ripe cherries", GrowthPanels.TICKS_CAP, GrowthRuns.Result::ticks);
    }
}
