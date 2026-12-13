package com.wally.coffee.explore.chart;

import com.wally.coffee.explore.plot.Heatmap;
import com.wally.coffee.sim.brew.Flavour;

/** One colour per flavour, shared by every map. */
final class Flavours {
    private Flavours() {}

    static String colour(Flavour flavour) {
        return switch (flavour) {
            case SOUR -> "#E6C84A";
            case BALANCED -> "#009E73";
            case BITTER -> "#8c5a2b";
            case WEAK -> "#9ecae1";
            case STRONG -> "#b0357a";
        };
    }

    static Heatmap keys(Heatmap map) {
        for (Flavour flavour : Flavour.values()) {
            map.key(flavour.id(), colour(flavour));
        }
        return map;
    }
}
