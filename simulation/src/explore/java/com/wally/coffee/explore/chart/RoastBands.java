package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.sim.roast.RoastSimulator;

/** The development ranges the roast levels sit in, as shaded bands, taken from the roasting rules. */
final class RoastBands {
    private static final String UNDER = "#9ecae1";
    private static final String LIGHT = "#e6b86a";
    private static final String MEDIUM = "#b5793c";
    private static final String DARK = "#6b3f1d";
    private static final String BURNT = "#2b2b2b";

    private RoastBands() {}

    static LineChart add(LineChart chart, boolean horizontal, double top) {
        band(chart, horizontal, 0, RoastSimulator.LIGHT_DEVELOPMENT, UNDER, "underdeveloped");
        band(chart, horizontal, RoastSimulator.LIGHT_DEVELOPMENT, RoastSimulator.MEDIUM_DEVELOPMENT, LIGHT, "light");
        band(chart, horizontal, RoastSimulator.MEDIUM_DEVELOPMENT, RoastSimulator.DARK_DEVELOPMENT, MEDIUM, "medium");
        band(chart, horizontal, RoastSimulator.DARK_DEVELOPMENT, RoastSimulator.BURNT_DEVELOPMENT, DARK, "dark");
        band(chart, horizontal, RoastSimulator.BURNT_DEVELOPMENT, top, BURNT, "burnt");
        return chart;
    }

    private static void band(LineChart chart, boolean horizontal, double from, double to, String color, String label) {
        if (horizontal) {
            chart.bandY(from, to, color, label);
        } else {
            chart.bandX(from, to, color, label);
        }
    }
}
