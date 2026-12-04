package com.wally.coffee.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.batch.CoffeeBatches;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.drying.DryingState;
import com.wally.coffee.sim.drying.DryingStatus;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

// Holds up to four lots of cherries, each drying on its own. Time only passes for the lots while the rack is loaded.
public class DryingRackBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    public static final int LOT_SIZE = 16;
    // One exact step per second is plenty for something that takes many minutes
    public static final int STEP_TICKS = 20;

    private final List<Lot> lots = new ArrayList<>(SLOTS);

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRYING_RACK.get(), pos, state);
    }

    /** The cherries as they were put on, and what has happened to them since. */
    public record Lot(ItemStack cherries, DryingState state) {
        static final Codec<Lot> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.CODEC.fieldOf("cherries").forGetter(Lot::cherries),
                Codec.DOUBLE.fieldOf("moisture").forGetter(lot -> lot.state.moisture),
                Codec.DOUBLE.fieldOf("lowest_moisture").forGetter(lot -> lot.state.lowestMoisture),
                Codec.DOUBLE.fieldOf("spoilage").forGetter(lot -> lot.state.spoilage)
        ).apply(i, (cherries, moisture, lowest, spoilage) -> new Lot(cherries, new DryingState(moisture, lowest, spoilage))));

        public CoffeeBatch origin() {
            return CoffeeBatches.fromCherries(this.cherries).orElseThrow();
        }

        /** The quality the cherries had before they were first dried, which drying damage is taken from. */
        public double startQuality() {
            return DryingBatches.startQuality(this.origin(), Optional.ofNullable(this.cherries.get(ModDataComponents.DRYING.get())));
        }

        /** The batch the cherries would come off as now. */
        public CoffeeBatch dried() {
            return DryingBatches.toBatch(this.state, this.origin(), this.startQuality());
        }

        public DryingStatus status() {
            return DryingSimulator.status(this.state);
        }

        boolean ready() {
            return this.status() == DryingStatus.DRIED || this.status() == DryingStatus.OVER_DRIED;
        }

        // What comes off the rack: the cherries as they were if nothing happened to them, otherwise dried cherries
        ItemStack takenOff() {
            if (!DryingBatches.changed(CoffeeBatches.dryingState(this.cherries).orElseThrow(), this.state)) {
                return this.cherries.copy();
            }
            ItemStack dried = new ItemStack(ModItems.DRIED_CHERRIES.get(), this.cherries.getCount());
            dried.set(ModDataComponents.BATCH.get(), this.dried());
            dried.set(ModDataComponents.DRYING.get(), DryingBatches.history(this.state, this.startQuality()));
            return dried;
        }
    }

    public List<Lot> lots() {
        return List.copyOf(this.lots);
    }

    public boolean isFull() {
        return this.lots.size() >= SLOTS;
    }

    /** Spreads up to one lot of the given cherries in a free slot and returns how many were taken from the stack. */
    public int add(ItemStack stack) {
        Optional<DryingState> state = CoffeeBatches.dryingState(stack);
        if (this.isFull() || stack.isEmpty() || state.isEmpty()) {
            return 0;
        }
        int count = Math.min(stack.getCount(), LOT_SIZE);
        this.lots.add(new Lot(stack.copyWithCount(count), state.get()));
        this.update();
        return count;
    }

    /** Takes off the driest ready lot, or with {@code anyLot} the driest lot whether it is ready or not. */
    public Optional<ItemStack> take(boolean anyLot) {
        Optional<Lot> lot = this.lots.stream().filter(l -> anyLot || l.ready()).min(Comparator.comparingDouble(l -> l.state.moisture));
        return lot.map(taken -> {
            this.lots.remove(taken);
            this.update();
            return taken.takenOff();
        });
    }

    public Optional<Lot> driest() {
        return this.lots.stream().min(Comparator.comparingDouble(l -> l.state.moisture));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DryingRackBlockEntity rack) {
        // Offset by position so a field of racks does not all step in the same tick
        if (!rack.lots.isEmpty() && Math.floorMod(level.getGameTime() + pos.hashCode(), STEP_TICKS) == 0) {
            rack.dry(EnvironmentSampler.sampleDrying((ServerLevel) level, pos), STEP_TICKS);
        }
    }

    /** Advances every lot by {@code ticks} under the given conditions. */
    public void dry(DryingConditions conditions, long ticks) {
        for (Lot lot : this.lots) {
            CoffeeBatch origin = lot.origin();
            DryingSimulator.step(lot.state, origin.species(), origin.sourceGrade(), conditions, ticks);
        }
        this.update();
    }

    // Saves the lots and brings the visible state in line with them
    private void update() {
        this.setChanged();
        if (this.level == null) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        if (state.hasProperty(DryingRackBlock.CONTENTS)) {
            BlockState shown = state.setValue(DryingRackBlock.CONTENTS, this.contents());
            if (shown != state) {
                this.level.setBlock(this.worldPosition, shown, Block.UPDATE_CLIENTS);
            }
        }
    }

    // Good coffee waiting to be taken off matters most, then mould
    private DryingRackBlock.Contents contents() {
        if (this.lots.isEmpty()) {
            return DryingRackBlock.Contents.EMPTY;
        }
        if (this.lots.stream().anyMatch(l -> l.ready() && !DryingBatches.mouldy(l.state))) {
            return DryingRackBlock.Contents.READY;
        }
        return this.lots.stream().anyMatch(l -> DryingBatches.mouldy(l.state))
                ? DryingRackBlock.Contents.MOULDY : DryingRackBlock.Contents.DRYING;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            this.lots.forEach(lot -> Block.popResource(this.level, pos, lot.takenOff()));
            this.lots.clear();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("lots", Lot.CODEC.listOf(), this.lots);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.lots.clear();
        input.read("lots", Lot.CODEC.listOf()).orElse(List.of()).stream()
                .filter(lot -> CoffeeBatches.fromCherries(lot.cherries).isPresent())
                .limit(SLOTS)
                .forEach(this.lots::add);
    }
}
