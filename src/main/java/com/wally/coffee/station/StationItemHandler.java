package com.wally.coffee.station;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * What hoppers and pipes see of a station: one slot to put things in and one to take finished things out, on every
 * side. The station keeps its own rules: the input slot only takes what {@link StationBlockEntity#loadable} allows,
 * and the output slot only offers the station's {@linkplain StationBlockEntity#output() output} or what an empty hand
 * would take off it as finished.
 *
 * <p>A station's state is too rich to copy for every transaction, so this only counts what a transaction put in and
 * took out, and the station does the real loading and taking off once the root transaction commits.
 */
final class StationItemHandler extends SnapshotJournal<StationItemHandler.Pending> implements ResourceHandler<ItemResource> {
    static final int INPUT = 0;
    static final int OUTPUT = 1;

    private final StationBlockEntity<?> station;
    // What the open transactions have put in and taken out so far
    private ItemResource loaded = ItemResource.EMPTY;
    private int loadedCount;
    private int taken;

    record Pending(ItemResource loaded, int loadedCount, int taken) {}

    StationItemHandler(StationBlockEntity<?> station) {
        this.station = station;
    }

    // The output on offer: what is waiting in the output, or else the next finished take-off
    private ItemStack offered() {
        ItemStack output = this.station.outputStack();
        return output.isEmpty() ? this.station.peekFinished() : output;
    }

    @Override
    public int size() {
        return 2;
    }

    @Override
    public ItemResource getResource(int index) {
        if (index != OUTPUT) {
            return ItemResource.EMPTY;
        }
        ItemStack offered = this.offered();
        return offered.getCount() > this.taken ? ItemResource.of(offered) : ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return index == OUTPUT ? Math.max(0, this.offered().getCount() - this.taken) : 0;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        if (index != INPUT) {
            return 0;
        }
        return resource.isEmpty() ? Item.DEFAULT_MAX_STACK_SIZE : this.isValid(index, resource) ? resource.getMaxStackSize() : 0;
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return index == INPUT && this.station.accepts(resource.toStack());
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        if (index != INPUT || amount == 0 || this.station.isRemoved()) {
            return 0;
        }
        // One kind of item per transaction, so the station can load it in one go
        if (this.loadedCount > 0 && !this.loaded.equals(resource)) {
            return 0;
        }
        int inserted = Math.min(amount, this.station.loadable(resource.toStack(this.loadedCount + amount)) - this.loadedCount);
        if (inserted <= 0) {
            return 0;
        }
        this.updateSnapshots(transaction);
        this.loaded = resource;
        this.loadedCount += inserted;
        return inserted;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        if (index != OUTPUT || amount == 0 || this.station.isRemoved()) {
            return 0;
        }
        ItemStack offered = this.offered();
        if (!resource.matches(offered)) {
            return 0;
        }
        int extracted = Math.min(amount, offered.getCount() - this.taken);
        if (extracted <= 0) {
            return 0;
        }
        this.updateSnapshots(transaction);
        this.taken += extracted;
        return extracted;
    }

    @Override
    protected Pending createSnapshot() {
        return new Pending(this.loaded, this.loadedCount, this.taken);
    }

    @Override
    protected void revertToSnapshot(Pending snapshot) {
        this.loaded = snapshot.loaded();
        this.loadedCount = snapshot.loadedCount();
        this.taken = snapshot.taken();
    }

    // Takes off first, since loading could change what was on offer
    @Override
    protected void onRootCommit(Pending originalState) {
        ItemResource loaded = this.loaded;
        int loadedCount = this.loadedCount;
        int taken = this.taken;
        this.loaded = ItemResource.EMPTY;
        this.loadedCount = 0;
        this.taken = 0;
        if (this.station.isRemoved()) {
            return;
        }
        if (taken > 0) {
            this.station.handOut(taken);
        }
        if (loadedCount > 0) {
            this.station.load(loaded.toStack(loadedCount));
        }
    }
}
