package com.wally.coffee.sim.drink;

import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.roast.Roast;

/**
 * What drinking a cup of coffee does, from its extraction and quality score.
 *
 * <p>A cup that tastes right (balanced or strong) gives energy and focus for a while: longer the better its quality
 * score, so any such cup helps, even one of poor beans. A balanced cup of fine coffee or better is great: its focus is
 * stronger, and specialty coffee's energy too. A strong cup kicks harder but wears off sooner.
 *
 * <p>A cup that tastes wrong (sour, bitter or weak), or one roasted with a defect, is bad: no lift, and a short, mild
 * penalty that lasts longer the worse the cup is. A cup without an extraction, saved before extraction existed, is taken
 * as balanced, so it is ordinary unless its roast was defective; a cup without any batch is {@link #plain()}.
 */
public final class Drinking {
    // Lift of a cup that tastes right: this long at quality 0, and this much longer per point of quality. An ordinary cup
    // (quality about 40) lasts about 3.5 minutes and a great one 5 to 6, so a cup is worth the work behind it next to a
    // vanilla potion
    static final double LIFT_SECONDS = 90;
    static final double LIFT_SECONDS_PER_QUALITY = 3;
    // A strong cup's lift is one level stronger but wears off sooner
    static final double STRONG_DURATION = 0.75;
    // Penalty of a bad cup: this long at quality 100, and this much longer per point of quality lost
    static final double PENALTY_SECONDS = 10;
    static final double PENALTY_SECONDS_PER_QUALITY_LOST = 0.2;

    private Drinking() {}

    /** What drinking the cup does. Works on any batch; one without an extraction counts as balanced. */
    public static Drink drink(CoffeeBatch cup) {
        boolean defective = cup.roast().map(Roast::defective).orElse(false);
        Flavour flavour = cup.extraction().map(Extraction::flavour).orElse(Flavour.BALANCED);
        double quality = cup.quality();
        if (defective) {
            return bad(Feeling.QUEASY, quality);
        }
        return switch (flavour) {
            case SOUR -> bad(Feeling.QUEASY, quality);
            case BITTER -> bad(Feeling.JITTERS, quality);
            case WEAK -> bad(Feeling.SLUGGISH, quality);
            case BALANCED, STRONG -> lift(flavour, cup.grade(), quality);
        };
    }

    /** A cup with no batch at all, such as one given by command: an ordinary cup of standard coffee. */
    public static Drink plain() {
        return lift(Flavour.BALANCED, FruitGrade.STANDARD, CoffeeBatch.startingQuality(FruitGrade.STANDARD));
    }

    private static Drink lift(Flavour flavour, FruitGrade grade, double quality) {
        boolean great = flavour == Flavour.BALANCED && grade.compareTo(FruitGrade.FINE) >= 0;
        double duration = (LIFT_SECONDS + quality * LIFT_SECONDS_PER_QUALITY) * (flavour == Flavour.STRONG ? STRONG_DURATION : 1);
        int seconds = (int) Math.round(duration);
        int focus = great || flavour == Flavour.STRONG ? 2 : 1;
        int energy = great && grade == FruitGrade.SPECIALTY ? 2 : 1;
        List<Dose> doses = new ArrayList<>();
        doses.add(new Dose(Feeling.ENERGY, seconds, energy));
        doses.add(new Dose(Feeling.FOCUS, seconds, focus));
        return new Drink(great ? Verdict.GREAT : Verdict.ORDINARY, doses);
    }

    private static Drink bad(Feeling feeling, double quality) {
        int seconds = (int) Math.round(PENALTY_SECONDS + (CoffeeBatch.MAX_PERCENT - quality) * PENALTY_SECONDS_PER_QUALITY_LOST);
        return new Drink(Verdict.BAD, List.of(new Dose(feeling, seconds, 1)));
    }
}
