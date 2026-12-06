package com.wally.coffee.drying;

import com.wally.coffee.station.StationBlockEntity;
import com.wally.coffee.world.EnvironmentSampler;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.wally.coffee.world.NbtInput;
import com.wally.coffee.world.NbtOutput;

// Holds up to four lots of cherries, each drying on its own. Time only passes for the lots while the rack is loaded.
public class DryingRackBlockEntity extends StationBlockEntity<DryingRackBlock.Contents> {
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

    // The lot an empty hand takes off next: the driest ready one, or with anyLot the driest one
    private Optional<Lot> next(boolean anyLot) {
        return this.lots.stream().filter(l -> anyLot || l.ready()).min(Comparator.comparingDouble(l -> l.state.moisture));
    }

    /** Takes off the driest ready lot, or with {@code anyLot} the driest lot whether it is ready or not. */
    public Optional<ItemStack> take(boolean anyLot) {
        return this.next(anyLot).map(taken -> {
            this.lots.remove(taken);
            this.update();
            return taken.takenOff();
        });
    }

    // Automation offers cherries one at a time, so the newest lot takes more of the same cherries until it holds a full
    // lot, as long as it hasn't noticeably started drying; after that the next cherries start a new lot
    private Optional<Lot> toppable(ItemStack stack) {
        if (this.lots.isEmpty()) {
            return Optional.empty();
        }
        Lot newest = this.lots.getLast();
        boolean fits = newest.cherries.getCount() < LOT_SIZE && ItemStack.isSameItemSameComponents(newest.cherries, stack);
        return fits && CoffeeBatches.dryingState(stack).filter(start -> !DryingBatches.changed(start, newest.state)).isPresent()
                ? Optional.of(newest) : Optional.empty();
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return CoffeeBatches.fromCherries(stack).isPresent();
    }

    @Override
    protected int loadable(ItemStack stack) {
        if (CoffeeBatches.dryingState(stack).isEmpty()) {
            return 0;
        }
        Optional<Lot> lot = this.toppable(stack);
        if (lot.isPresent()) {
            return Math.min(stack.getCount(), LOT_SIZE - lot.get().cherries.getCount());
        }
        return this.isFull() ? 0 : Math.min(stack.getCount(), LOT_SIZE);
    }

    @Override
    protected void load(ItemStack stack) {
        Optional<Lot> lot = this.toppable(stack);
        if (lot.isEmpty()) {
            this.add(stack);
            return;
        }
        Lot newest = lot.get();
        int had = newest.cherries.getCount();
        int count = Math.min(stack.getCount(), LOT_SIZE - had);
        DryingState mixed = DryingState.mix(newest.state, had, CoffeeBatches.dryingState(stack).orElseThrow(), count);
        this.lots.set(this.lots.size() - 1, new Lot(newest.cherries.copyWithCount(had + count), mixed));
        this.update();
    }

    // Only ready lots, as for a player's empty hand without sneaking
    @Override
    protected ItemStack peekFinished() {
        return this.next(false).map(Lot::takenOff).orElse(ItemStack.EMPTY);
    }

    @Override
    protected ItemStack takeFinished() {
        return this.take(false).orElse(ItemStack.EMPTY);
    }

    public Optional<Lot> driest() {
        return this.lots.stream().min(Comparator.comparingDouble(l -> l.state.moisture));
    }

    @Override
    public void tick(Level level, BlockPos pos) {
        // Offset by position so a field of racks does not all step in the same tick
        if (!this.lots.isEmpty() && Math.floorMod(level.getGameTime() + pos.hashCode(), STEP_TICKS) == 0) {
            this.dry(EnvironmentSampler.sampleDrying((ServerLevel) level, pos), STEP_TICKS);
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

    @Override
    protected EnumProperty<DryingRackBlock.Contents> contentsProperty() {
        return DryingRackBlock.CONTENTS;
    }

    // Good coffee waiting to be taken off matters most, then mould. Dried cherries left in the output count as ready.
    @Override
    protected DryingRackBlock.Contents shownContents() {
        if (!this.outputStack().isEmpty()) {
            return DryingRackBlock.Contents.READY;
        }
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
    protected List<ItemStack> spill() {
        List<ItemStack> spilled = this.lots.stream().map(Lot::takenOff).toList();
        this.lots.clear();
        return spilled;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NbtOutput output = new NbtOutput(tag, registries);
        output.store("lots", Lot.CODEC.listOf(), this.lots);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NbtInput input = new NbtInput(tag, registries);
        this.lots.clear();
        input.read("lots", Lot.CODEC.listOf()).orElse(List.of()).stream()
                .filter(lot -> CoffeeBatches.fromCherries(lot.cherries).isPresent())
                .limit(SLOTS)
                .forEach(this.lots::add);
    }
}
