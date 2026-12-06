package com.wally.coffee.station;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.items.IItemHandler;

// What every processing station shares: it ticks while loaded, shows what it holds in its block state, spills what it
// holds when it is broken, and lets hoppers and pipes load it and take finished things out through one item handler.
// A station supplies its own rules, saving and contents.
public abstract class StationBlockEntity<C extends Comparable<C>> extends BlockEntity {
    // Finished things taken off for automation that it has not collected yet, such as the rest of a lot a hopper
    // started taking, or the empty bottles left by water a hopper poured in
    private ItemStack output = ItemStack.EMPTY;
    private final StationItemHandler items = new StationItemHandler(this);

    protected StationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** The item handler hoppers and pipes use, on every side. */
    public IItemHandler itemHandler() {
        return this.items;
    }

    /** One game tick of work. The station's block ticker calls this only while the chunk is loaded, so it pauses otherwise. */
    public abstract void tick(Level level, BlockPos pos);

    /** The contents property on the station's block, which the block state mirrors. */
    protected abstract Property<C> contentsProperty();

    /** What the block state should show for what the station holds now. */
    protected abstract C shownContents();

    /** Takes out everything the station holds, other than its output, for dropping when the block is broken. */
    protected abstract List<ItemStack> spill();

    /** Called when the block state's contents actually change, after they have been set. */
    protected void contentsChanged(C contents) {}

    /** Whether automation may ever put this kind of item in the station, whatever it holds now. */
    protected abstract boolean accepts(ItemStack stack);

    /**
     * How many of the stack automation could put in now, under the same rules and limits a player has. Must not change
     * the station. Automation offers items one at a time, so a station should let a load it has not started on be topped up.
     */
    protected abstract int loadable(ItemStack stack);

    /** Puts in what {@link #loadable} allowed, from automation. */
    protected abstract void load(ItemStack stack);

    /**
     * What an empty hand would take off the station now as finished, without taking it; empty while nothing is finished.
     * Automation never gets anything a player could not take, nor anything still being made.
     */
    protected ItemStack peekFinished() {
        return ItemStack.EMPTY;
    }

    /** Takes off what {@link #peekFinished} showed. */
    protected ItemStack takeFinished() {
        return ItemStack.EMPTY;
    }

    /** A copy of what waits in the output for automation to collect. */
    public ItemStack output() {
        return this.output.copy();
    }

    protected ItemStack outputStack() {
        return this.output;
    }

    /** How many of {@code stack} still fit in the output. */
    protected int outputRoom(ItemStack stack) {
        if (this.output.isEmpty()) {
            return stack.getMaxStackSize();
        }
        return ItemStack.isSameItemSameComponents(this.output, stack) ? this.output.getMaxStackSize() - this.output.getCount() : 0;
    }

    /** Adds to the output; the caller checked {@link #outputRoom} first. */
    protected void addOutput(ItemStack stack) {
        if (this.output.isEmpty()) {
            this.output = stack.copy();
        } else {
            this.output.grow(stack.getCount());
        }
        this.setChanged();
    }

    /** Takes everything out of the output, for a player's empty hand. */
    public Optional<ItemStack> takeOutput() {
        if (this.output.isEmpty()) {
            return Optional.empty();
        }
        ItemStack taken = this.output;
        this.output = ItemStack.EMPTY;
        this.update();
        return Optional.of(taken);
    }

    // Automation took {@code count} from the output slot: from the output, or else from a finished load it now takes off
    // whole, so the rest keep the same batch and stack together
    void handOut(int count) {
        if (this.output.isEmpty()) {
            this.output = this.takeFinished();
        }
        this.output.shrink(count);
        this.update();
    }

    // Saves, and brings the block state's contents in line with what the station holds
    protected void update() {
        this.setChanged();
        if (this.level == null) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        Property<C> property = this.contentsProperty();
        if (state.hasProperty(property)) {
            C contents = this.shownContents();
            BlockState shown = state.setValue(property, contents);
            if (shown != state) {
                this.level.setBlock(this.worldPosition, shown, Block.UPDATE_CLIENTS);
                this.contentsChanged(contents);
            }
        }
    }

    // Called by the block just before it is removed (1.21.1 has no block entity hook for it)
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            List<ItemStack> spilled = new ArrayList<>(this.spill());
            spilled.add(this.output);
            this.output = ItemStack.EMPTY;
            spilled.forEach(stack -> Block.popResource(this.level, pos, stack));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!this.output.isEmpty()) {
            tag.put("output", this.output.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.output = tag.contains("output") ? ItemStack.parse(registries, tag.get("output")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
    }
}
