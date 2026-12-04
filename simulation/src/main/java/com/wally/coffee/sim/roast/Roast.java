package com.wally.coffee.sim.roast;

import java.util.Objects;

/**
 * How a batch was roasted, as it travels on the batch once the beans are off the heat.
 *
 * @param outcome     light, medium, dark or defective
 * @param defect      why the roast is defective, or {@link RoastDefect#NONE}
 * @param development how far the beans developed after first crack; see {@link RoastResult#development}
 */
public record Roast(RoastOutcome outcome, RoastDefect defect, double development) {
    public Roast {
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(defect, "defect");
        if ((outcome == RoastOutcome.DEFECTIVE) != (defect != RoastDefect.NONE)) {
            throw new IllegalArgumentException("a " + outcome.id() + " roast can't have defect " + defect.id());
        }
        if (!(development >= 0) || Double.isInfinite(development)) {
            throw new IllegalArgumentException("development must be 0 or more, was " + development);
        }
    }

    public boolean defective() {
        return this.defect != RoastDefect.NONE;
    }
}
