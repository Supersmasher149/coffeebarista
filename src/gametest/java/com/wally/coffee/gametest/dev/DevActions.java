package com.wally.coffee.gametest.dev;

import java.util.Locale;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.drying.DryingStatus;
import com.wally.coffee.sim.plant.Environment;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.PlantCondition;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.world.EnvironmentSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

// The work of each `dev` subcommand on the block at a position. Each returns the one-line reply.
final class DevActions {
    // Mild, dry, sunny: where a rack's lots dry steadily, whatever the weather at the rack
    private static final DryingConditions MILD = new DryingConditions(0.8F, 0.4F, true, false, false);
    private static final int DRYING_STEP = 20;
    private static final int ROAST_STEP = 5;
    private static final int MAX_ROAST_TICKS = 20_000;
    // Used when nothing hot is under the pan
    private static final double DEFAULT_HEAT = 0.8;

    private DevActions() {}

    static String plant(ServerLevel level, BlockPos pos, GrowthStage stage, PlantCondition condition) throws CommandSyntaxException {
        CoffeePlantBlockEntity entity = plantAt(level, pos);
        PlantState plant = entity.plant();
        plant.stage = stage;
        plant.progress = 0;
        plant.diseased = condition == PlantCondition.DISEASED;
        plant.stress = 0;
        plant.health = 100;
        // Wilting is judged on hydration; otherwise leave the plant well watered so it stays what was asked for
        plant.hydration = condition == PlantCondition.WILTING ? 10 : Math.max(plant.hydration, 70);
        // Flowers set before the stage after, so a plant set to bear fruit has fruit to pick
        plant.pollination = stage.ordinal() >= GrowthStage.GREEN.ordinal() ? 1 : 0;
        CoffeePlantBlock.update(level, pos, entity);
        return "Plant at " + pos.toShortString() + " set to " + stage.id() + ", " + plant.condition().id() + ".";
    }

    static String genetics(ServerLevel level, BlockPos pos, int[] traits) throws CommandSyntaxException {
        CoffeePlantBlockEntity entity = plantAt(level, pos);
        Genetics old = entity.genetics();
        Genetics set = new Genetics(old.species(), traits[0], traits[1], traits[2], traits[3], traits[4], traits[5], old.generation());
        entity.setGenetics(set);
        return "Plant at " + pos.toShortString() + " now has vigor " + set.vigor() + ", yield " + set.yield() + ", quality "
                + set.quality() + ", drought " + set.droughtTolerance() + ", temperature " + set.temperatureTolerance()
                + ", disease " + set.diseaseResistance() + " (" + set.varietyCode() + ").";
    }

    static String give(Player player, ItemStack stack) {
        ItemStack given = stack.copy();
        if (!player.getInventory().add(stack)) {
            net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), stack);
        }
        return "Gave " + given.getCount() + " " + given.getHoverName().getString() + ".";
    }

    /** Completes what the station is doing; {@code roast} names the roast a pan should reach (medium if null). */
    static String finish(ServerLevel level, BlockPos pos, String roast) throws CommandSyntaxException {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof DryingRackBlockEntity rack) {
            return finishRack(rack);
        }
        if (entity instanceof RoastingPanBlockEntity pan) {
            return finishPan(level, pos, pan, roast == null ? "medium" : roast);
        }
        if (entity instanceof PourOverBrewerBlockEntity brewer) {
            return finishBrewer(brewer);
        }
        throw DevCommand.error("Look at a drying rack, roasting pan or carafe brewer.");
    }

    private static String finishRack(DryingRackBlockEntity rack) throws CommandSyntaxException {
        if (rack.lots().isEmpty()) {
            throw DevCommand.error("The rack is empty.");
        }
        int dried = 0;
        for (DryingRackBlockEntity.Lot lot : rack.lots()) {
            CoffeeBatch origin = lot.origin();
            // Stop at the first moment in the ideal window; a lot already past it stays as it is
            for (int i = 0; lot.status() != DryingStatus.DRIED && lot.status() != DryingStatus.OVER_DRIED && i < 200_000; i++) {
                DryingSimulator.step(lot.state(), origin.species(), origin.sourceGrade(), MILD, DRYING_STEP);
            }
            dried++;
        }
        // A step of no time just saves the rack and shows its new state
        rack.dry(MILD, 0);
        return dried + " lot" + (dried == 1 ? "" : "s") + " on the rack dried to the ideal window.";
    }

    private static String finishPan(ServerLevel level, BlockPos pos, RoastingPanBlockEntity pan, String target) throws CommandSyntaxException {
        RoastOutcome wanted = DevCommand.parse(RoastOutcome.values(), RoastOutcome::id, target, "roast");
        if (wanted == RoastOutcome.DEFECTIVE) {
            throw DevCommand.error("Pick a roast of light, medium or dark.");
        }
        if (pan.isEmpty()) {
            throw DevCommand.error("Nothing in the pan.");
        }
        double heat = RoastingPanBlockEntity.heatBelow(level, pos).level();
        heat = heat > 0 ? heat : DEFAULT_HEAT;
        int ticks = 0;
        while (pan.preview().orElseThrow().outcome() != wanted && ticks < MAX_ROAST_TICKS) {
            pan.heat(heat, ROAST_STEP);
            ticks += ROAST_STEP;
        }
        var result = pan.preview().orElseThrow();
        return "Roast advanced " + String.format(Locale.ROOT, "%.0f", ticks / 20.0) + " s to " + result.outcome().id()
                + (result.defective() ? " (" + result.defect().id() + ")" : "") + ", development "
                + String.format(Locale.ROOT, "%.2f", result.development()) + ". Take the beans off to keep them.";
    }

    private static String finishBrewer(PourOverBrewerBlockEntity brewer) throws CommandSyntaxException {
        if (brewer.stage() != PourOverBrewerBlock.Stage.BREWING) {
            throw DevCommand.error("The brewer isn't brewing (it is " + brewer.stage().getSerializedName() + ").");
        }
        brewer.brew(PourOver.ticks(brewer.drawdown()));
        return "Brew drawn down: " + brewer.cups() + " cup" + (brewer.cups() == 1 ? "" : "s") + " ready.";
    }

    /** What the sampler sees at a plant or a drying rack. */
    static String environment(ServerLevel level, BlockPos pos) throws CommandSyntaxException {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof CoffeePlantBlockEntity) {
            Environment e = EnvironmentSampler.sample(level, pos);
            return "Plant environment at " + pos.toShortString() + ": temperature " + String.format(Locale.ROOT, "%.2f", e.temperature())
                    + " (effective " + String.format(Locale.ROOT, "%.2f", e.effectiveTemperature()) + "), altitude " + e.altitude()
                    + ", water " + e.waterNearby() + ", raining " + e.raining() + ", soil " + e.soil().name().toLowerCase(Locale.ROOT)
                    + ", light " + e.light() + ", shaded " + e.shaded() + ", pollen donors " + EnvironmentSampler.pollenDonors(level, pos).size() + ".";
        }
        if (entity instanceof DryingRackBlockEntity) {
            DryingConditions c = EnvironmentSampler.sampleDrying(level, pos);
            return "Rack conditions at " + pos.toShortString() + ": temperature " + String.format(Locale.ROOT, "%.2f", c.temperature())
                    + ", humidity " + String.format(Locale.ROOT, "%.2f", c.humidity()) + ", sunlit " + c.sunlit() + ", raining "
                    + c.raining() + ", sheltered " + c.sheltered() + ".";
        }
        throw DevCommand.error("Look at a coffee plant or a drying rack.");
    }

    private static CoffeePlantBlockEntity plantAt(ServerLevel level, BlockPos pos) throws CommandSyntaxException {
        if (level.getBlockEntity(pos) instanceof CoffeePlantBlockEntity entity) {
            return entity;
        }
        throw DevCommand.error("Look at a coffee plant.");
    }
}
