package com.wally.coffee.explore.chart;

import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.LineChart;
import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.drink.Dose;
import com.wally.coffee.sim.drink.Drink;
import com.wally.coffee.sim.drink.Drinking;
import com.wally.coffee.sim.drink.Feeling;
import com.wally.coffee.sim.drink.Verdict;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;

public final class DrinkingEffects implements Chart {
    private record Kind(String name, Flavour flavour, Feeling feeling, String color, boolean dashed) {}

    private static final List<Kind> KINDS = List.of(
            new Kind("Balanced cup: energy", Flavour.BALANCED, Feeling.ENERGY, Palette.GREEN, false),
            new Kind("Balanced cup: focus", Flavour.BALANCED, Feeling.FOCUS, Palette.BLUE, true),
            new Kind("Strong cup: energy", Flavour.STRONG, Feeling.ENERGY, Palette.ORANGE, false),
            new Kind("Strong cup: focus", Flavour.STRONG, Feeling.FOCUS, Palette.VERMILLION, true),
            new Kind("Sour cup: queasy", Flavour.SOUR, Feeling.QUEASY, Palette.PINK, false),
            new Kind("Bitter cup: jitters", Flavour.BITTER, Feeling.JITTERS, Palette.GREY, true),
            new Kind("Weak cup: sluggish", Flavour.WEAK, Feeling.SLUGGISH, Palette.SKY, false));

    @Override
    public Stage stage() {
        return Stage.DRINKING;
    }

    @Override
    public String id() {
        return "drinking-effects";
    }

    @Override
    public String title() {
        return "What a cup does, by quality score";
    }

    @Override
    public String caption() {
        return "Look for where the shaded verdict changes (ordinary to great at fine grade), whether any good cup beats "
                + "a bad one by a clear margin, and how long a bad cup lasts compared with a lift.";
    }

    @Override
    public String render() {
        return "<div class=\"panels\"><div class=\"panel\"><h4>Seconds</h4>"
                + chart("Effect length (seconds)", Dose::seconds, 0) + "</div><div class=\"panel\"><h4>Level</h4>"
                + chart("Effect level (1 = level I)", Dose::level, 3) + "</div></div>";
    }

    private static String chart(String yTitle, ToDoubleFunction<Dose> value, double top) {
        double[] quality = Reference.range(0, 100, 1);
        LineChart chart = new LineChart("Quality score of the cup", yTitle).xRange(0, 100);
        if (top > 0) chart.yRange(0, top);
        verdictBands(chart);
        for (Kind kind : KINDS) {
            double[] ys = new double[quality.length];
            for (int i = 0; i < ys.length; i++) {
                ys[i] = drink(kind.flavour(), quality[i]).doses().stream().filter(d -> d.feeling() == kind.feeling())
                        .mapToDouble(value).findFirst().orElse(Double.NaN);
            }
            chart.series(kind.name(), kind.color(), kind.dashed(), quality, ys);
        }
        return chart.render();
    }

    /** Shades where a balanced cup is ordinary and where it is great, found by asking the rules at each score. */
    private static void verdictBands(LineChart chart) {
        Map<Verdict, String> colours = Map.of(Verdict.ORDINARY, "#cbd5e1", Verdict.GREAT, "#fde68a", Verdict.BAD, "#fca5a5");
        int start = 0;
        Verdict current = drink(Flavour.BALANCED, 0).verdict();
        for (int q = 1; q <= 100; q++) {
            Verdict v = q < 100 ? drink(Flavour.BALANCED, q).verdict() : null;
            if (v != current) {
                chart.bandX(start, q == 100 ? 100 : q, colours.get(current), "balanced cup is " + current.id());
                start = q;
                current = v;
            }
        }
    }

    private static Drink drink(Flavour flavour, double quality) {
        Grind grind = new Grind(GrindSize.MEDIUM, 78);
        CoffeeBatch cup = new CoffeeBatch(Reference.SPECIES, FruitGrade.FINE, 5, quality)
                .withRoast(Reference.mediumRoast()).withGrind(grind).withBrew(new Brew(15, 250, 200))
                .withExtraction(new Extraction(20, 1.3, flavour));
        return Drinking.drink(cup);
    }
}
