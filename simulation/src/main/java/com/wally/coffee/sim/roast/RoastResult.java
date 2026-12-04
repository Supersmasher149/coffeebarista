package com.wally.coffee.sim.roast;

/**
 * What a roast produced, as it would be if the beans came off the heat now.
 *
 * @param outcome     light, medium, dark or defective
 * @param defect      why the roast is defective, or {@link RoastDefect#NONE}
 * @param quality     from 0 to 100, on the same scale as the cherry grades it started from
 * @param development how far the beans developed after first crack; 0 before it. Levels change at
 *                    {@link RoastSimulator#MEDIUM_DEVELOPMENT}, {@link RoastSimulator#DARK_DEVELOPMENT} and
 *                    {@link RoastSimulator#BURNT_DEVELOPMENT}, so it can also drive a bean colour
 * @param moisture    water left in the beans, in percent
 * @param seconds     how long the roast ran
 */
public record RoastResult(RoastOutcome outcome, RoastDefect defect, double quality, double development, double moisture,
        double seconds) {
    public boolean defective() {
        return this.defect != RoastDefect.NONE;
    }
}
