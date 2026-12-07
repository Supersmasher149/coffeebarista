package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;

public final class GrowthYield implements Chart {
    @Override
    public Stage stage() {
        return Stage.GROWTH;
    }

    @Override
    public String id() {
        return "growth-yield";
    }

    @Override
    public String title() {
        return "Cherries per first harvest";
    }

    @Override
    public String caption() {
        return "Look at how far Robusta without a partner falls below Robusta with one, and how much soil and water "
                + "move the yield compared with temperature.";
    }

    @Override
    public String render() {
        return GrowthPanels.render("Cherries in the first picking", 8, GrowthRuns.Result::yield);
    }
}
