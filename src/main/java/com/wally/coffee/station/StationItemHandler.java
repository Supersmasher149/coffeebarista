package com.wally.coffee.station;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What hoppers and pipes see of a station: one slot to put things in and one to take finished things out, on every
 * side. The station keeps its own rules: the input slot only takes what {@link StationBlockEntity#loadable} allows,
 * and the output slot only offers the station's {@linkplain StationBlockEntity#output() output} or what an empty hand
 * would take off it as finished.
 *
 * <p>A simulated call changes nothing. A real one loads or takes off at once, so there is nothing to count or revert
 * (1.21.1 has no transactions; this is the {@link IItemHandler} form of the 26.3 handler).
 */
final class StationItemHandler implements IItemHandler {
    static final int INPUT = 0;
    static final int OUTPUT = 1;

    private final StationBlockEntity<?> station;

    StationItemHandler(StationBlockEntity<?> station) {
        this.station = station;
    }

    // The output on offer: what is waiting in the output, or else the next finished take-off
    private ItemStack offered() {
        ItemStack output = this.station.outputStack();
        return output.isEmpty() ? this.station.peekFinished() : output;
    }

    @Override
    public int getSlots() {
        return 2;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == OUTPUT ? this.offered().copy() : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot == INPUT ? Item.ABSOLUTE_MAX_STACK_SIZE : 0;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == INPUT && !stack.isEmpty() && this.station.accepts(stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != INPUT || stack.isEmpty() || this.station.isRemoved() || !this.station.accepts(stack)) {
            return stack;
        }
        int inserted = Math.min(stack.getCount(), this.station.loadable(stack));
        if (inserted <= 0) {
            return stack;
        }
        if (!simulate) {
            this.station.load(stack.copyWithCount(inserted));
        }
        return stack.copyWithCount(stack.getCount() - inserted);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != OUTPUT || amount <= 0 || this.station.isRemoved()) {
            return ItemStack.EMPTY;
        }
        ItemStack offered = this.offered();
        int extracted = Math.min(amount, offered.getCount());
        if (offered.isEmpty() || extracted <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack result = offered.copyWithCount(extracted);
        if (!simulate) {
            this.station.handOut(extracted);
        }
        return result;
    }
}
