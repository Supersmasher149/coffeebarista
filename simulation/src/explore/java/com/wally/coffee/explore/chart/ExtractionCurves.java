package com.wally.coffee.explore.chart;

import java.util.function.ToDoubleFunction;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;

public final class ExtractionCurves implements Chart {
    private static final double MAX_SECONDS = 600;

    @Override
    public Stage stage() {
        return Stage.BREWING;
    }

    @Override
    public String id() {
        return "extraction-curves";
    }

    @Override
    public String title() {
        return "Yield and strength against contact time";
    }

    @Override
    public String caption() {
        return "Look for how long each grind size spends inside the green ideal bands (yield on the left, strength on the right): "
                + "a long plateau is forgiving, a quick crossing is hard to hit. One dose, one pour, medium roast.";
    }

    @Override
    public String render() {
        return "<div class=\"panels\"><div class=\"panel\"><h4>Yield</h4>"
                + chart("Yield (% of the dose dissolved)", Extraction::yield, Extraction.IDEAL_YIELD_LOW, Extraction.IDEAL_YIELD_HIGH, 30)
                + "</div><div class=\"panel\"><h4>Strength</h4>"
                + chart("Strength (% dissolved coffee in the cup)", Extraction::strength, Extraction.IDEAL_STRENGTH_LOW, Extraction.IDEAL_STRENGTH_HIGH, 2)
                + "</div></div>";
    }

    private static String chart(String yTitle, ToDoubleFunction<Extraction> value, double low, double high, double top) {
        double[] seconds = Reference.range(0, MAX_SECONDS, 5);
        seconds[0] = 1;
        LineChart chart = new LineChart("Contact time (seconds)", yTitle).xRange(0, MAX_SECONDS).yRange(0, top);
        chart.bandY(low, high, Palette.IDEAL, "ideal");
        for (GrindSize size : GrindSize.values()) {
            Grind grind = HandGrinder.grind(Reference.mediumRoast(), size);
            double[] ys = new double[seconds.length];
            for (int i = 0; i < ys.length; i++) {
                ys[i] = value.applyAsDouble(Reference.measure(Reference.SPECIES, Reference.mediumRoast(), grind,
                        new Brew(PourOver.DOSE_PER_GROUNDS, PourOver.WATER_PER_POUR, seconds[i])));
            }
            chart.series(size.id(), GrindTurns.colour(size), false, seconds, ys);
        }
        return chart.render();
    }
}
