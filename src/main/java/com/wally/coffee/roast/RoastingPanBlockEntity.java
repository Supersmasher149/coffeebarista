package com.wally.coffee.roast;

import com.wally.coffee.station.StationBlockEntity;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTags;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.roast.RoastBatches;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastPhase;
import com.wally.coffee.sim.roast.RoastResult;
import com.wally.coffee.sim.roast.RoastSimulator;
import com.wally.coffee.sim.roast.RoastState;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.wally.coffee.world.NbtInput;
import com.wally.coffee.world.NbtOutput;

// Roasts one charge of green coffee at a time over the heat source below it. Time only passes while the pan is loaded.
public class RoastingPanBlockEntity extends StationBlockEntity<RoastingPanBlock.Contents> {
    public static final int CHARGE_SIZE = 16;

    // The green coffee as it went in; empty when the pan is empty
    private ItemStack beans = ItemStack.EMPTY;
    private RoastState roast = new RoastState();

    public RoastingPanBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ROASTING_PAN.get(), pos, state);
    }

    private static final Codec<RoastState> ROAST_STATE = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("bean_temperature").forGetter(s -> s.beanTemperature),
            Codec.DOUBLE.fieldOf("moisture").forGetter(s -> s.moisture),
            Codec.DOUBLE.fieldOf("development").forGetter(s -> s.development),
            Codec.INT.fieldOf("ticks").forGetter(s -> s.ticks),
            Codec.INT.fieldOf("browning_ticks").forGetter(s -> s.browningTicks),
            Codec.INT.fieldOf("first_crack_tick").forGetter(s -> s.firstCrackTick),
            Codec.DOUBLE.fieldOf("scorch").forGetter(s -> s.scorch)
    ).apply(i, RoastState::restore));

    /** Green coffee that can go in a pan: it carries a batch and has not been roasted. */
    public static Optional<CoffeeBatch> roastable(ItemStack stack) {
        CoffeeBatch batch = stack.get(ModDataComponents.BATCH.get());
        return stack.is(ModItems.GREEN_COFFEE.get()) && batch != null && batch.roast().isEmpty() ? Optional.of(batch) : Optional.empty();
    }

    /** The heat a pan at {@code pos} gets from the block under it. */
    public static RoastHeat heatBelow(BlockGetter level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.hasProperty(BlockStateProperties.LIT) && !below.getValue(BlockStateProperties.LIT)) {
            return RoastHeat.OFF;
        }
        if (below.is(ModTags.SEARING_ROASTING_HEAT)) return RoastHeat.SEARING;
        if (below.is(ModTags.HIGH_ROASTING_HEAT)) return RoastHeat.HIGH;
        if (below.is(ModTags.MEDIUM_ROASTING_HEAT)) return RoastHeat.MEDIUM;
        if (below.is(ModTags.LOW_ROASTING_HEAT)) return RoastHeat.LOW;
        return RoastHeat.OFF;
    }

    public boolean isEmpty() {
        return this.beans.isEmpty();
    }

    public ItemStack beans() {
        return this.beans.copy();
    }

    public RoastState roast() {
        return this.roast;
    }

    private CoffeeBatch green() {
        return roastable(this.beans).orElseThrow();
    }

    /** What the beans would become if they came off now. Empty when the pan is empty. */
    public Optional<RoastResult> preview() {
        return this.isEmpty() ? Optional.empty() : Optional.of(RoastSimulator.finish(RoastBatches.input(this.green()), this.roast));
    }

    /** Pours up to one charge of the given green coffee into an empty pan and returns how many were taken. */
    public int add(ItemStack stack) {
        Optional<CoffeeBatch> batch = roastable(stack);
        if (!this.isEmpty() || batch.isEmpty()) {
            return 0;
        }
        int count = Math.min(stack.getCount(), CHARGE_SIZE);
        this.beans = stack.copyWithCount(count);
        this.roast = RoastState.charge(RoastBatches.input(batch.get()));
        this.update();
        return count;
    }

    /** Takes the beans off: roasted coffee once they have started browning, green coffee before that. */
    public Optional<ItemStack> take() {
        if (this.isEmpty()) {
            return Optional.empty();
        }
        ItemStack taken = this.takenOff();
        this.beans = ItemStack.EMPTY;
        this.roast = new RoastState();
        this.update();
        return Optional.of(taken);
    }

    private ItemStack takenOff() {
        CoffeeBatch after = RoastBatches.toBatch(this.green(), this.roast);
        ItemStack stack = RoastBatches.started(this.roast)
                ? new ItemStack(ModItems.ROASTED_COFFEE.get(), this.beans.getCount())
                : this.beans.copy();
        stack.set(ModDataComponents.BATCH.get(), after);
        return stack;
    }

    // Automation pours beans in one at a time, so a charge takes more of the same green coffee until it is full, as long
    // as the beans haven't started browning
    private boolean toppable(ItemStack stack) {
        return !this.isEmpty() && this.beans.getCount() < CHARGE_SIZE && !RoastBatches.started(this.roast)
                && this.roast.phase() == RoastPhase.DRYING && ItemStack.isSameItemSameComponents(this.beans, stack);
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return roastable(stack).isPresent();
    }

    @Override
    protected int loadable(ItemStack stack) {
        if (roastable(stack).isEmpty()) {
            return 0;
        }
        if (this.isEmpty()) {
            return Math.min(stack.getCount(), CHARGE_SIZE);
        }
        return this.toppable(stack) ? Math.min(stack.getCount(), CHARGE_SIZE - this.beans.getCount()) : 0;
    }

    @Override
    protected void load(ItemStack stack) {
        if (this.isEmpty()) {
            this.add(stack);
        } else if (this.toppable(stack)) {
            int had = this.beans.getCount();
            int count = Math.min(stack.getCount(), CHARGE_SIZE - had);
            this.roast = RoastState.topUp(this.roast, had, RoastBatches.input(this.green()), count);
            this.beans.grow(count);
            this.update();
        }
    }

    // Roasted coffee once the beans have started browning; before that an empty hand would only get green coffee back
    @Override
    protected ItemStack peekFinished() {
        return !this.isEmpty() && RoastBatches.started(this.roast) ? this.takenOff() : ItemStack.EMPTY;
    }

    @Override
    protected ItemStack takeFinished() {
        return this.take().orElse(ItemStack.EMPTY);
    }

    @Override
    public void tick(Level level, BlockPos pos) {
        if (!this.isEmpty()) {
            this.heat(heatBelow(level, pos).level(), 1);
        }
    }

    /** Roasts the beans for {@code ticks} at the given heat, from 0 to 1. */
    public void heat(double heat, int ticks) {
        if (this.isEmpty()) {
            return;
        }
        // Cold beans on a cold pan don't change, so there is nothing to save
        if (heat <= 0 && this.roast.beanTemperature <= RoastSimulator.AMBIENT + 0.5) {
            return;
        }
        RoastSimulator.advance(RoastBatches.input(this.green()), this.roast, heat, ticks);
        this.update();
    }

    @Override
    protected RoastingPanBlock.Contents shownContents() {
        return RoastingPanBlock.Contents.of(this);
    }

    @Override
    protected EnumProperty<RoastingPanBlock.Contents> contentsProperty() {
        return RoastingPanBlock.CONTENTS;
    }

    // A sound everyone nearby hears as the beans reach a cue, so a player looking away still notices
    @Override
    protected void contentsChanged(RoastingPanBlock.Contents contents) {
        switch (contents) {
            case FIRST_CRACK -> this.level.playSound(null, this.worldPosition, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 1.0F, 1.6F);
            case SECOND_CRACK -> this.level.playSound(null, this.worldPosition, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.7F, 2.0F);
            case SMOKING -> this.level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.8F);
            default -> {}
        }
    }

    @Override
    protected List<ItemStack> spill() {
        if (this.isEmpty()) {
            return List.of();
        }
        ItemStack taken = this.takenOff();
        this.beans = ItemStack.EMPTY;
        return List.of(taken);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NbtOutput output = new NbtOutput(tag, registries);
        if (!this.isEmpty()) {
            output.store("beans", ItemStack.CODEC, this.beans);
            output.store("roast", ROAST_STATE, this.roast);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NbtInput input = new NbtInput(tag, registries);
        this.beans = input.read("beans", ItemStack.CODEC).filter(stack -> roastable(stack).isPresent()).orElse(ItemStack.EMPTY);
        this.roast = this.isEmpty() ? new RoastState() : input.read("roast", ROAST_STATE)
                .orElseGet(() -> RoastState.charge(RoastBatches.input(this.green())));
    }
}
