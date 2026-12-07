package com.wally.coffee.explore.chart;

import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.explore.Chart;
import com.wally.coffee.explore.Stage;
import com.wally.coffee.explore.plot.Frame;
import com.wally.coffee.explore.plot.Heatmap;
import com.wally.coffee.explore.plot.Svg;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;

public final class TimeGrindMap implements Chart {
    private static final double MAX_SECONDS = 600;
    private static final double STEP = 5;

    @Override
    public Stage stage() {
        return Stage.BREWING;
    }

    @Override
    public String id() {
        return "extraction-time-grind";
    }

    @Override
    public String title() {
        return "Flavour by contact time and grind size";
    }

    @Override
    public String caption() {
        return "Look for the green balanced band in each row and whether the brewer's own drawdown (white dot) lands inside it; "
                + "yield and strength show on hover. Medium roast, one dose and one pour.";
    }

    @Override
    public String render() {
        GrindSize[] sizes = GrindSize.values();
        double[] xEdges = Reference.range(0, MAX_SECONDS, STEP);
        double[] yEdges = Reference.range(0, sizes.length, 1);
        Heatmap map = new Heatmap("Contact time (seconds)", "Grind size set on the hand grinder", xEdges, yEdges);
        List<Frame.Tick> ticks = new ArrayList<>();
        for (int r = 0; r < sizes.length; r++) {
            GrindSize size = sizes[sizes.length - 1 - r];
            Grind grind = HandGrinder.grind(Reference.mediumRoast(), size);
            ticks.add(new Frame.Tick(r + 0.5, size.id()));
            for (int c = 0; c < map.columns(); c++) {
                double seconds = map.xCentre(c);
                Extraction e = Reference.measure(Reference.SPECIES, Reference.mediumRoast(), grind, new Brew(PourOver.DOSE_PER_GROUNDS, PourOver.WATER_PER_POUR, seconds));
                map.cell(r, c, Flavours.colour(e.flavour()), size.id() + ", " + Svg.label(seconds, 0) + " s: " + e.flavour().id()
                        + " (yield " + Svg.label(e.yield(), 1) + "%, strength " + Svg.label(e.strength(), 2) + "%)");
            }
            double drawdown = PourOver.drawdown(grind, PourOver.DOSE_PER_GROUNDS, PourOver.WATER_PER_POUR);
            if (drawdown <= MAX_SECONDS) {
                map.mark(drawdown, r + 0.5, "Carafe brewer's drawdown at " + size.id() + " (consistency " + Svg.label(grind.consistency(), 0) + "%): " + Svg.label(drawdown, 0) + " s");
            }
        }
        map.yTicks(ticks).markKey("the carafe brewer's own drawdown for that setting");
        return Flavours.keys(map).render();
    }
}
