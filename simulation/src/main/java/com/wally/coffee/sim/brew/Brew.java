package com.wally.coffee.sim.brew;

/**
 * How a cup was brewed, as it travels on the batch from the brewer to the cup.
 *
 * @param dose    grams of ground coffee in the filter
 * @param water   millilitres of water poured through it
 * @param seconds how long the water was in contact with the grounds, from the first pour until the bed drained
 * @param scale   how much longer than an ordinary one-dose, one-pour brew this brew is expected to be in contact: the
 *                brewer that made it knows ({@link PourOver#brewScale} for the pour-over), and extraction measures
 *                {@code seconds} against it without knowing the brewer
 */
public record Brew(double dose, double water, double seconds, double scale) {
    public Brew {
        positive(dose, "dose");
        positive(water, "water");
        positive(seconds, "seconds");
        positive(scale, "scale");
    }

    /** A pour-over brew: its scale comes from the pour-over's own rule for this dose and water. */
    public Brew(double dose, double water, double seconds) {
        this(dose, water, seconds, PourOver.brewScale(dose, water));
    }

    /** Millilitres of water per gram of coffee: 16 or so for an ordinary cup. Lower is stronger. */
    public double ratio() {
        return this.water / this.dose;
    }

    private static void positive(double value, String name) {
        if (!(value > 0) || Double.isInfinite(value)) {
            throw new IllegalArgumentException(name + " must be more than 0, was " + value);
        }
    }
}
