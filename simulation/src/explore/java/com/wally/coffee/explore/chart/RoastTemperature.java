package com.wally.coffee.explore.chart;

import java.util.List;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.LineChart.Symbol;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.explore.plot.Svg;
import com.wally.coffee.sim.roast.RoastSimulator;

public final class RoastTemperature implements Chart {
    @Override
    public Stage stage() {
        return Stage.ROASTING;
    }

    @Override
    public String id() {
        return "roast-temperature";
    }

    @Override
    public String title() {
        return "Bean temperature at each heat tier";
    }

    @Override
    public String caption() {
        return "Look for the pause near 100 °C while water boils off, the dots where each tier reaches first crack, "
                + "and which tiers take more than a minute or never get there.";
    }

    @Override
    public String render() {
        LineChart chart = new LineChart("Seconds in the pan", "Bean temperature (°C)")
                .xRange(0, RoastRuns.SECONDS).yRange(0, RoastSimulator.MAX_PAN_TEMPERATURE + 10);
        chart.lineY(RoastSimulator.BROWNING_TEMPERATURE, Palette.GREY, "browning " + Svg.label(RoastSimulator.BROWNING_TEMPERATURE, 0) + " °C");
        chart.lineY(RoastSimulator.FIRST_CRACK_TEMPERATURE, Palette.DANGER, "first crack " + Svg.label(RoastSimulator.FIRST_CRACK_TEMPERATURE, 0) + " °C");
        for (RoastRuns.Tier tier : RoastRuns.TIERS) {
            List<RoastRuns.Sample> samples = RoastRuns.run(tier);
            String name = tier.heat().id() + " heat (pan " + Svg.label(RoastSimulator.panTemperature(tier.heat().level()), 0) + " °C)";
            chart.series(name, tier.color(), false,
                    samples.stream().mapToDouble(RoastRuns.Sample::seconds).toArray(),
                    samples.stream().mapToDouble(RoastRuns.Sample::temperature).toArray());
            samples.stream().filter(RoastRuns.Sample::cracked).findFirst().ifPresent(s ->
                    chart.mark(s.seconds(), s.temperature(), Symbol.DOT, tier.color(),
                            "First crack: " + tier.heat().id() + " heat at " + Svg.label(s.seconds(), 0) + " s"));
        }
        return chart.render();
    }
}
