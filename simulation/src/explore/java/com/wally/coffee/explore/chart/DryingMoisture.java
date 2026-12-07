package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.LineChart.Symbol;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.explore.plot.Svg;
import com.wally.coffee.sim.drying.DryingSimulator;

import java.util.List;

public final class DryingMoisture implements Chart {
    @Override
    public Stage stage() {
        return Stage.DRYING;
    }

    @Override
    public String id() {
        return "drying-moisture";
    }

    @Override
    public String title() {
        return "Moisture of fresh cherries on a rack";
    }

    @Override
    public String caption() {
        return "Look for each line's dot where it enters the green hulling window, how long that takes, and the crosses "
                + "where cherries turn mouldy; a line that dips under the window has over-dried.";
    }

    @Override
    public String render() {
        LineChart chart = new LineChart("In-game hours since loading at dawn (24 h = one day)", "Moisture (% of weight)")
                .xRange(0, DryingRuns.HOURS).yRange(0, 65);
        chart.bandY(DryingSimulator.IDEAL_MIN, DryingSimulator.IDEAL_MAX, Palette.IDEAL, "ideal for hulling");
        chart.lineY(DryingSimulator.HULLABLE_MAX, Palette.GREY, "hullable at or below " + Svg.label(DryingSimulator.HULLABLE_MAX, 1) + "%");
        double mould = DryingRuns.mouldSpoilage();
        for (DryingRuns.Place place : DryingRuns.PLACES) {
            List<DryingRuns.Sample> samples = DryingRuns.run(place, Reference.SPECIES);
            double[] xs = samples.stream().mapToDouble(DryingRuns.Sample::hour).toArray();
            double[] ys = samples.stream().mapToDouble(s -> s.state().moisture).toArray();
            chart.series(place.name(), place.color(), false, xs, ys);
            samples.stream().filter(s -> s.state().moisture <= DryingSimulator.IDEAL_MAX).findFirst().ifPresent(s ->
                    chart.mark(s.hour(), s.state().moisture, Symbol.DOT, place.color(),
                            "Reaches the ideal window: " + place.name() + " at hour " + s.hour()));
            samples.stream().filter(s -> s.state().spoilage >= mould).findFirst().ifPresent(s ->
                    chart.mark(s.hour(), s.state().moisture, Symbol.CROSS, Palette.DANGER,
                            "Turns mouldy: " + place.name() + " at hour " + s.hour()));
        }
        return chart.render();
    }
}
