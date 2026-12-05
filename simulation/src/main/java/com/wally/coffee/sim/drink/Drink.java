package com.wally.coffee.sim.drink;

import java.util.List;
import java.util.Objects;

/**
 * What drinking one cup does: the drinker's verdict and the feelings it leaves.
 *
 * @param verdict what the drinker makes of the cup
 * @param doses   the feelings it gives, each at most once; good ones only for an ordinary or great cup, bad ones only for
 *                a bad cup
 */
public record Drink(Verdict verdict, List<Dose> doses) {
    public Drink {
        Objects.requireNonNull(verdict, "verdict");
        doses = List.copyOf(doses);
        if (doses.stream().map(Dose::feeling).distinct().count() != doses.size()) {
            throw new IllegalArgumentException("each feeling at most once: " + doses);
        }
        boolean bad = verdict == Verdict.BAD;
        if (doses.stream().anyMatch(dose -> dose.feeling().good() == bad)) {
            throw new IllegalArgumentException(verdict.id() + " cup with " + doses);
        }
    }
}
