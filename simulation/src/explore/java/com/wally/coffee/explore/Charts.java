package com.wally.coffee.explore;

import java.util.List;

import com.wally.coffee.explore.chart.DoseWaterMap;
import com.wally.coffee.explore.chart.DrinkingEffects;
import com.wally.coffee.explore.chart.DryingMoisture;
import com.wally.coffee.explore.chart.DryingSpoilage;
import com.wally.coffee.explore.chart.ExtractionCurves;
import com.wally.coffee.explore.chart.GrindConsistency;
import com.wally.coffee.explore.chart.GrindTurns;
import com.wally.coffee.explore.chart.GrowthLongRun;
import com.wally.coffee.explore.chart.GrowthSummary;
import com.wally.coffee.explore.chart.GrowthTime;
import com.wally.coffee.explore.chart.GrowthYield;
import com.wally.coffee.explore.chart.RoastDevelopment;
import com.wally.coffee.explore.chart.RoastTemperature;
import com.wally.coffee.explore.chart.TimeGrindMap;

/** Every chart on the page, in order. A new chart is one class and one line here. */
public final class Charts {
    private Charts() {}

    public static List<Chart> all() {
        return List.of(
                new GrowthTime(), new GrowthYield(), new GrowthLongRun(), new GrowthSummary(),
                new DryingMoisture(), new DryingSpoilage(),
                new RoastTemperature(), new RoastDevelopment(),
                new GrindTurns(), new GrindConsistency(),
                new TimeGrindMap(), new DoseWaterMap(), new ExtractionCurves(),
                new DrinkingEffects());
    }
}
