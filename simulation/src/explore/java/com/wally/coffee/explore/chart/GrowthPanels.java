package com.wally.coffee.explore.chart;

import java.util.function.ToDoubleFunction;

import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.plant.Soil;

/** One panel per growth case, with a line per soil, solid with water nearby and dashed without. */
final class GrowthPanels {
    static final double TICKS_CAP = 150;
    private static final float FROM = 0.3F;
    private static final float TO = 2.0F;
    private static final float STEP = 0.05F;

    private GrowthPanels() {}

    static String render(String yTitle, double yMax, ToDoubleFunction<GrowthRuns.Result> value) {
        StringBuilder sb = new StringBuilder("<div class=\"panels\">");
        double[] temperatures = Reference.range(FROM, TO, STEP);
        for (GrowthRuns.Case c : GrowthRuns.CASES) {
            LineChart chart = new LineChart("Biome temperature (plains 0.8, jungle 0.95, desert 2.0)", yTitle).yRange(0, yMax);
            for (Soil soil : Soil.values()) {
                for (boolean water : new boolean[] { true, false }) {
                    double[] ys = new double[temperatures.length];
                    for (int i = 0; i < ys.length; i++) {
                        ys[i] = Math.min(yMax, value(value, GrowthRuns.firstFruit(c.species(), c.partner(), soil, water, (float) temperatures[i])));
                    }
                    chart.series(name(soil, water), colour(soil), !water, temperatures, ys);
                }
            }
            chart.bandX(c.species().minTemperature(), c.species().maxTemperature(), Palette.GREEN, "comfortable");
            sb.append("<div class=\"panel\"><h4>").append(c.name()).append("</h4>").append(chart.render()).append("</div>");
        }
        return sb.append("</div>").toString();
    }

    private static double value(ToDoubleFunction<GrowthRuns.Result> value, GrowthRuns.Result result) {
        return value.applyAsDouble(result);
    }

    private static String name(Soil soil, boolean water) {
        String s = soil.name().charAt(0) + soil.name().substring(1).toLowerCase();
        return s + " soil, " + (water ? "water nearby" : "no water");
    }

    private static String colour(Soil soil) {
        return switch (soil) {
            case POOR -> Palette.VERMILLION;
            case NORMAL -> Palette.BLUE;
            case RICH -> Palette.GREEN;
        };
    }
}
