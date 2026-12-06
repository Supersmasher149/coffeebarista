package com.wally.coffee.grind;

import com.wally.coffee.station.StationBlockEntity;
import java.util.List;
import java.util.Optional;

import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.wally.coffee.world.NbtInput;
import com.wally.coffee.world.NbtOutput;

// Holds one load of roasted coffee and counts the crank turns put into it. Nothing happens between turns, so it never
// ticks. Its block state's contents are whether beans sit in the hopper.
public class HandGrinderBlockEntity extends StationBlockEntity<Boolean> {
    public static final int LOAD_SIZE = 16;

    // The roasted coffee as it went in; empty when the grinder is empty
    private ItemStack beans = ItemStack.EMPTY;
    private int turns;

    public HandGrinderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HAND_GRINDER.get(), pos, state);
    }

    /** Roasted coffee that can go in a grinder: whole beans carrying a roasted, unground batch. */
    public static Optional<CoffeeBatch> grindable(ItemStack stack) {
        CoffeeBatch batch = stack.get(ModDataComponents.BATCH.get());
        return stack.is(ModItems.ROASTED_COFFEE.get()) && batch != null && HandGrinder.grindable(batch) ? Optional.of(batch) : Optional.empty();
    }

    public boolean isEmpty() {
        return this.beans.isEmpty();
    }

    public ItemStack beans() {
        return this.beans.copy();
    }

    /** Crank turns put into the present load so far. */
    public int turns() {
        return this.turns;
    }

    /** The setting on the grinder's adjuster, kept in the block state so it shows. */
    public GrindSize setting() {
        BlockState state = this.getBlockState();
        return state.hasProperty(HandGrinderBlock.GRIND) ? state.getValue(HandGrinderBlock.GRIND).size() : GrindSize.MEDIUM;
    }

    /** Crank turns the present load needs at the present setting; 0 when empty. */
    public int turnsNeeded() {
        return this.isEmpty() ? 0 : HandGrinder.turns(this.roasted(), this.setting());
    }

    private CoffeeBatch roasted() {
        return grindable(this.beans).orElseThrow();
    }

    /**
     * Pours in up to one load of roasted coffee and returns how many were taken. A load that hasn't been turned yet can
     * be topped up with more of the same beans; different beans wait until the grinder is empty.
     */
    public int add(ItemStack stack) {
        if (grindable(stack).isEmpty()) {
            return 0;
        }
        if (this.isEmpty()) {
            int count = Math.min(stack.getCount(), LOAD_SIZE);
            this.beans = stack.copyWithCount(count);
            this.turns = 0;
            this.update();
            return count;
        }
        if (this.turns > 0 || !ItemStack.isSameItemSameComponents(stack, this.beans)) {
            return 0;
        }
        int count = Math.min(stack.getCount(), LOAD_SIZE - this.beans.getCount());
        if (count > 0) {
            this.beans.grow(count);
            this.update();
        }
        return count;
    }

    /** One turn of the crank. Returns the grounds once the load is fully ground, and empties the grinder. */
    public Optional<ItemStack> crank() {
        if (this.isEmpty()) {
            return Optional.empty();
        }
        this.turns++;
        if (this.turns < this.turnsNeeded()) {
            this.setChanged();
            return Optional.empty();
        }
        ItemStack ground = new ItemStack(ModItems.GROUND_COFFEE.get(), this.beans.getCount());
        ground.set(ModDataComponents.BATCH.get(), HandGrinder.grind(this.roasted(), this.setting()));
        this.clear();
        return Optional.of(ground);
    }

    /** Takes the beans back out whole. Turns already put in are lost. */
    public Optional<ItemStack> take() {
        if (this.isEmpty()) {
            return Optional.empty();
        }
        ItemStack taken = this.beans.copy();
        this.clear();
        return Optional.of(taken);
    }

    private void clear() {
        this.beans = ItemStack.EMPTY;
        this.turns = 0;
        this.update();
    }

    @Override
    public void tick(Level level, BlockPos pos) {}

    @Override
    protected BooleanProperty contentsProperty() {
        return HandGrinderBlock.LOADED;
    }

    @Override
    protected Boolean shownContents() {
        return !this.isEmpty();
    }

    @Override
    protected List<ItemStack> spill() {
        if (this.isEmpty()) {
            return List.of();
        }
        ItemStack taken = this.beans;
        this.beans = ItemStack.EMPTY;
        this.turns = 0;
        return List.of(taken);
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return grindable(stack).isPresent();
    }

    // As for a player: an empty grinder takes a load, and one not yet turned takes more of the same beans
    @Override
    protected int loadable(ItemStack stack) {
        if (grindable(stack).isEmpty()) {
            return 0;
        }
        if (this.isEmpty()) {
            return Math.min(stack.getCount(), LOAD_SIZE);
        }
        return this.turns == 0 && ItemStack.isSameItemSameComponents(stack, this.beans) ? Math.min(stack.getCount(), LOAD_SIZE - this.beans.getCount()) : 0;
    }

    @Override
    protected void load(ItemStack stack) {
        this.add(stack);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NbtOutput output = new NbtOutput(tag, registries);
        if (!this.isEmpty()) {
            output.store("beans", ItemStack.CODEC, this.beans);
            output.putInt("turns", this.turns);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NbtInput input = new NbtInput(tag, registries);
        this.beans = input.read("beans", ItemStack.CODEC).filter(stack -> grindable(stack).isPresent()).orElse(ItemStack.EMPTY);
        this.turns = this.isEmpty() ? 0 : Math.max(0, input.getIntOr("turns", 0));
    }
}
