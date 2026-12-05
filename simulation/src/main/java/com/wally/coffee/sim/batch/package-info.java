/**
 * The coffee batch, and how it moves from picked cherries to a roast. Between steps a lot is only what its item stack
 * carries: the {@link com.wally.coffee.sim.batch.CoffeeBatch} and, on dried cherries, a
 * {@link com.wally.coffee.sim.drying.DryingHistory}. Each station turns that into its own working state and back:
 *
 * <ol>
 *   <li><b>Picking.</b> Cherries carry only their grade. The first processing step starts the batch with
 *       {@link com.wally.coffee.sim.batch.CoffeeBatch#fromCherries}.</li>
 *   <li><b>Drying rack.</b> Fresh cherries start from {@code DryingState.fresh}; dried cherries put back on resume with
 *       {@link com.wally.coffee.sim.drying.DryingBatches#resume}. The rack steps {@code DryingSimulator.step} with the
 *       batch's species and source grade. Taking a lot off gives {@link com.wally.coffee.sim.drying.DryingBatches#toBatch}
 *       (moisture and drying damage on the batch) and {@link com.wally.coffee.sim.drying.DryingBatches#history} (lowest
 *       moisture, spoilage and the quality drying started from), both judged from
 *       {@link com.wally.coffee.sim.drying.DryingBatches#startQuality}, so a lot dried in several goes is judged once.</li>
 *   <li><b>Hulling.</b> Only a {@link com.wally.coffee.sim.drying.DryingBatches#hullable} batch becomes green coffee, which
 *       keeps the batch unchanged and drops the history: green coffee never goes back on a rack.</li>
 *   <li><b>Roasting pan.</b> {@link com.wally.coffee.sim.roast.RoastBatches#input} roasts from the batch's own quality,
 *       so growing and drying carry through; {@link com.wally.coffee.sim.roast.RoastBatches#toBatch} gives the beans back,
 *       still green if they never browned, otherwise with the roast in the batch's {@code roast} field.</li>
 * </ol>
 *
 * <p>Grinding and brewing carry on the same way ({@code HandGrinder}, {@code PourOver}, {@code Extraction}). Every
 * step derives the batch with its {@code with} methods, so species and source grade reach the cup. The test
 * {@code CherryToRoastTest} walks a lot through these calls.
 */
package com.wally.coffee.sim.batch;
