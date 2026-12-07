package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.Heatmap;
import com.wally.coffee.explore.plot.Svg;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;

public final class DoseWaterMap implements Chart {
    private static final double MIN_DOSE = PourOver.DOSE_PER_GROUNDS / 2;
    private static final double MAX_DOSE = PourOver.DOSE_PER_GROUNDS * PourOver.MAX_GROUNDS;
    private static final double MIN_WATER = PourOver.WATER_PER_POUR / 2;
    private static final double MAX_WATER = PourOver.WATER_PER_POUR * PourOver.MAX_POURS;

    @Override
    public Stage stage() {
        return Stage.BREWING;
    }

    @Override
    public String id() {
        return "extraction-dose-water";
    }

    @Override
    public String title() {
        return "Flavour by dose and water";
    }

    @Override
    public String caption() {
        return "Look for which of the 16 white dots (what players can actually load) are balanced, and how little room the ratio leaves: "
                + "strong and weak sit on either side of the green band. Medium roast, medium grind, drawdown as the brewer times it.";
    }

    @Override
    public String render() {
        Grind grind = HandGrinder.grind(Reference.mediumRoast(), GrindSize.MEDIUM);
        double[] xEdges = Reference.range(MIN_DOSE, MAX_DOSE, 1.5);
        double[] yEdges = Reference.range(MIN_WATER, MAX_WATER, 25);
        Heatmap map = new Heatmap("Dose of ground coffee (g)", "Water poured (ml)", xEdges, yEdges);
        for (int r = 0; r < map.rows(); r++) {
            for (int c = 0; c < map.columns(); c++) {
                double dose = map.xCentre(c);
                double water = map.yCentre(r);
                Extraction e = brew(grind, dose, water);
                map.cell(r, c, Flavours.colour(e.flavour()), Svg.label(dose, 1) + " g, " + Svg.label(water, 0) + " ml (1:"
                        + Svg.label(water / dose, 1) + "): " + e.flavour().id() + ", yield " + Svg.label(e.yield(), 1)
                        + "%, strength " + Svg.label(e.strength(), 2) + "%");
            }
        }
        for (int grounds = 1; grounds <= PourOver.MAX_GROUNDS; grounds++) {
            for (int pours = 1; pours <= PourOver.MAX_POURS; pours++) {
                double dose = grounds * PourOver.DOSE_PER_GROUNDS;
                double water = pours * PourOver.WATER_PER_POUR;
                Extraction e = brew(grind, dose, water);
                map.mark(dose, water, grounds + " ground coffee, " + pours + " water: " + e.flavour().id() + " (yield "
                        + Svg.label(e.yield(), 1) + "%, strength " + Svg.label(e.strength(), 2) + "%, "
                        + PourOver.cups(grounds, pours) + " cups)");
            }
        }
        map.markKey("a combination a player can load: 1-4 ground coffee, 1-4 water");
        return Flavours.keys(map).render();
    }

    private static Extraction brew(Grind grind, double dose, double water) {
        double seconds = Math.max(1, Math.round(PourOver.drawdown(grind, dose, water)));
        return Reference.measure(Reference.SPECIES, Reference.mediumRoast(), grind, new Brew(dose, water, seconds));
    }
}
