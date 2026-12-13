package com.wally.coffee.explore.chart;

import java.util.List;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.LineChart.Symbol;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.explore.plot.Svg;

public final class DryingSpoilage implements Chart {
    @Override
    public Stage stage() {
        return Stage.DRYING;
    }

    @Override
    public String id() {
        return "drying-spoilage";
    }

    @Override
    public String title() {
        return "Spoilage while drying";
    }

    @Override
    public String caption() {
        return "Look for which places stay well under the red mould line, and how fast a damp or rainy rack climbs toward it.";
    }

    @Override
    public String render() {
        double mould = DryingRuns.mouldSpoilage();
        LineChart chart = new LineChart("In-game hours since loading at dawn", "Spoilage (quality points lost)")
                .xRange(0, DryingRuns.HOURS).yRange(0, mould * 1.3);
        chart.lineY(mould, Palette.DANGER, "mouldy at " + Svg.label(mould, 0) + " points: graded defective");
        for (DryingRuns.Place place : DryingRuns.PLACES) {
            List<DryingRuns.Sample> samples = DryingRuns.run(place, Reference.SPECIES);
            chart.series(place.name(), place.color(), false,
                    samples.stream().mapToDouble(DryingRuns.Sample::hour).toArray(),
                    samples.stream().mapToDouble(s -> s.state().spoilage).toArray());
            samples.stream().filter(s -> s.state().spoilage >= mould).findFirst().ifPresent(s ->
                    chart.mark(s.hour(), s.state().spoilage, Symbol.CROSS, Palette.DANGER, "Turns mouldy: " + place.name() + " at hour " + s.hour()));
        }
        return chart.render();
    }
}
