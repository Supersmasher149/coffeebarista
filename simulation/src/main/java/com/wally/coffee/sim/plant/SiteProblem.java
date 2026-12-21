package com.wally.coffee.sim.plant;

/** What is wrong with where a plant stands, each with a remedy of its own; see {@link GrowthSimulator#siteProblems}. */
public enum SiteProblem {
    TOO_HOT,
    TOO_COLD,
    TOO_DARK,
    /** Warm enough that direct sun hurts, but shade overhead would put it right. */
    SCORCHING
}
