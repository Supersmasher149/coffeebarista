package com.wally.coffee.explore.chart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.LineChart.Symbol;
import com.wally.coffee.explore.plot.Svg;
import com.wally.coffee.explore.plot.Table;
import com.wally.coffee.sim.roast.RoastResult;
import com.wally.coffee.sim.roast.RoastSimulator;

public final class RoastDevelopment implements Chart {
    private static final double TOP = 5;

    @Override
    public Stage stage() {
        return Stage.ROASTING;
    }

    @Override
    public String id() {
        return "roast-development";
    }

    @Override
    public String title() {
        return "Development and roast level";
    }

    @Override
    public String caption() {
        return "Look at how wide the medium and dark bands are in seconds for each tier: a narrow band is hard to stop in, "
                + "and the table shows what taking the beans off at the start of medium gives.";
    }

    @Override
    public String render() {
        LineChart chart = new LineChart("Seconds in the pan", "Development after first crack").xRange(0, RoastRuns.SECONDS).yRange(0, TOP);
        RoastBands.add(chart, true, TOP);
        List<List<String>> rows = new ArrayList<>();
        for (RoastRuns.Tier tier : RoastRuns.TIERS) {
            List<RoastRuns.Sample> samples = RoastRuns.run(tier);
            chart.series(tier.heat().id() + " heat", tier.color(), false,
                    samples.stream().mapToDouble(RoastRuns.Sample::seconds).toArray(),
                    samples.stream().mapToDouble(RoastRuns.Sample::development).toArray());
            samples.stream().filter(RoastRuns.Sample::cracked).findFirst().ifPresent(s ->
                    chart.mark(s.seconds(), s.development(), Symbol.DOT, tier.color(), "First crack: " + tier.heat().id() + " at " + Svg.label(s.seconds(), 0) + " s"));
            rows.add(row(tier, samples));
        }
        return chart.render() + Table.render(List.of("Heat", "First crack (s)", "Light from (s)", "Medium from (s)", "Dark from (s)",
                "Burnt from (s)", "Medium window (s)", "Off at medium start gives", "Quality"), rows);
    }

    private static List<String> row(RoastRuns.Tier tier, List<RoastRuns.Sample> samples) {
        Optional<RoastRuns.Sample> crack = samples.stream().filter(RoastRuns.Sample::cracked).findFirst();
        Optional<RoastRuns.Sample> light = RoastRuns.firstAt(samples, RoastSimulator.LIGHT_DEVELOPMENT);
        Optional<RoastRuns.Sample> medium = RoastRuns.firstAt(samples, RoastSimulator.MEDIUM_DEVELOPMENT);
        Optional<RoastRuns.Sample> dark = RoastRuns.firstAt(samples, RoastSimulator.DARK_DEVELOPMENT);
        Optional<RoastRuns.Sample> burnt = RoastRuns.firstAt(samples, RoastSimulator.BURNT_DEVELOPMENT);
        String window = medium.isPresent() && dark.isPresent() ? Svg.label(dark.get().seconds() - medium.get().seconds(), 0)
                : medium.isPresent() ? "over " + Svg.label(samples.get(samples.size() - 1).seconds() - medium.get().seconds(), 0) : "-";
        String gives = "-";
        String quality = "-";
        if (medium.isPresent()) {
            RoastResult result = medium.get().ifTakenOff();
            gives = result.defective() ? result.outcome().id() + " (" + result.defect().id() + ")" : result.outcome().id();
            quality = Svg.label(result.quality(), 0);
        }
        return List.of(tier.heat().id(), seconds(crack), seconds(light), seconds(medium), seconds(dark), seconds(burnt), window, gives, quality);
    }

    private static String seconds(Optional<RoastRuns.Sample> sample) {
        return sample.map(s -> Svg.label(s.seconds(), 0)).orElse("never");
    }
}
