package com.wally.coffee.sim.roast;

/**
 * The changing state of one roast in progress. Every field is a plain value, so a block entity can save it at any
 * point and carry on from the same place after a reload. Temperatures are in degrees Celsius.
 */
public final class RoastState {
    public static final int NOT_CRACKED = -1;

    public double beanTemperature = RoastSimulator.AMBIENT;
    // Percent of bean weight
    public double moisture;
    // Accumulated after first crack; see RoastResult#development
    public double development;
    public int ticks;
    // Ticks spent browning (hot enough, not yet cracked); too many bake the beans
    public int browningTicks;
    public int firstCrackTick = NOT_CRACKED;
    // Accumulated excess pan heat, in degree-seconds; past RoastSimulator.SCORCH_LIMIT the beans scorch
    public double scorch;

    /** A fresh roast of cold green beans, just poured into the pan. */
    public static RoastState charge(RoastInput beans) {
        RoastState state = new RoastState();
        state.moisture = beans.moisture();
        return state;
    }

    /**
     * A charge with more cold beans poured in, weighted by count. Only meant for a charge that has not started
     * browning: the new beans cool it and bring their own moisture, while the clock carries on from the charge.
     */
    public static RoastState topUp(RoastState charge, int chargeCount, RoastInput added, int addedCount) {
        RoastState fresh = charge(added);
        double total = chargeCount + addedCount;
        return restore(
                (charge.beanTemperature * chargeCount + fresh.beanTemperature * addedCount) / total,
                (charge.moisture * chargeCount + fresh.moisture * addedCount) / total,
                charge.development * chargeCount / total,
                charge.ticks, charge.browningTicks, charge.firstCrackTick,
                charge.scorch * chargeCount / total);
    }

    /** Rebuilds a saved roast. */
    public static RoastState restore(double beanTemperature, double moisture, double development, int ticks,
            int browningTicks, int firstCrackTick, double scorch) {
        RoastState state = new RoastState();
        state.beanTemperature = beanTemperature;
        state.moisture = moisture;
        state.development = development;
        state.ticks = ticks;
        state.browningTicks = browningTicks;
        state.firstCrackTick = firstCrackTick;
        state.scorch = scorch;
        return state;
    }

    public boolean cracked() {
        return this.firstCrackTick != NOT_CRACKED;
    }

    public double seconds() {
        return this.ticks * RoastSimulator.SECONDS_PER_TICK;
    }

    public RoastPhase phase() {
        if (!this.cracked()) {
            return this.beanTemperature < RoastSimulator.BROWNING_TEMPERATURE ? RoastPhase.DRYING : RoastPhase.BROWNING;
        }
        if (this.development < RoastSimulator.MEDIUM_DEVELOPMENT) return RoastPhase.FIRST_CRACK;
        if (this.development < RoastSimulator.DARK_DEVELOPMENT) return RoastPhase.DEVELOPING;
        if (this.development < RoastSimulator.BURNT_DEVELOPMENT) return RoastPhase.SECOND_CRACK;
        return RoastPhase.SMOKING;
    }
}
