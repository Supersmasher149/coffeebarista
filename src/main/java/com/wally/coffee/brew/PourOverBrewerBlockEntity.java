package com.wally.coffee.brew;

import com.wally.coffee.station.StationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTags;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.wally.coffee.world.NbtInput;
import com.wally.coffee.world.NbtOutput;

// One pour-over brew at a time: a paper filter in the carafe's cone, ground coffee in the filter, water poured over it,
// then cups filled from the carafe. Brewing only advances while the block is loaded.
public class PourOverBrewerBlockEntity extends StationBlockEntity<PourOverBrewerBlock.Stage> {
    // Whether a filter sits in the cone. Brewers saved before filters existed that held grounds count as having one.
    private boolean filter;
    // The item the filter came from, handed back with a dry filter; empty for a migrated filter, which has no item to give
    private ItemStack filterItem = ItemStack.EMPTY;
    // Ground coffee in the filter, as it went in; empty when the brewer is empty
    private ItemStack grounds = ItemStack.EMPTY;
    // Water poured so far, in pours (water bottles)
    private int pours;
    // Game ticks since the first pour
    private int ticks;
    // Cups left in the carafe; 0 until the water has drained through
    private int cups;

    public PourOverBrewerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POUR_OVER_BREWER.get(), pos, state);
    }

    /** Ground coffee that can go in the filter: it carries a ground, unbrewed batch. */
    public static Optional<CoffeeBatch> brewable(ItemStack stack) {
        CoffeeBatch batch = stack.get(ModDataComponents.BATCH.get());
        return stack.is(ModItems.GROUND_COFFEE.get()) && batch != null && PourOver.brewable(batch) ? Optional.of(batch) : Optional.empty();
    }

    /** Whether an item is a filter the carafe takes: anything in the {@code coffeebarista:brew_filters} tag. */
    public static boolean isFilter(ItemStack stack) {
        return stack.is(ModTags.BREW_FILTERS);
    }

    public boolean hasFilter() {
        return this.filter;
    }

    /** Whether everything in the cone is still dry, so an empty hand can take it back out. */
    public boolean isDry() {
        return this.filter && this.pours == 0;
    }

    public ItemStack grounds() {
        return this.grounds.copy();
    }

    public int pours() {
        return this.pours;
    }

    public int cups() {
        return this.cups;
    }

    public PourOverBrewerBlock.Stage stage() {
        if (!this.filter) {
            return PourOverBrewerBlock.Stage.EMPTY;
        }
        if (this.grounds.isEmpty()) {
            return PourOverBrewerBlock.Stage.FILTER;
        }
        if (this.pours == 0) {
            return PourOverBrewerBlock.Stage.GROUNDS;
        }
        return this.cups == 0 ? PourOverBrewerBlock.Stage.BREWING : PourOverBrewerBlock.Stage.READY;
    }

    /** Seconds of drawdown so far, on the brew's own clock. */
    public double seconds() {
        return this.ticks * PourOver.SECONDS_PER_TICK;
    }

    /** Seconds the water poured so far needs to drain through; 0 before any water. */
    public double drawdown() {
        return this.pours == 0 ? 0 : PourOver.drawdown(this.ground(), this.grounds.getCount(), this.pours);
    }

    private CoffeeBatch ground() {
        return brewable(this.grounds).orElseThrow();
    }

    /** Puts a filter in the empty cone; returns whether it went in. The caller takes one item from the stack. */
    public boolean addFilter(ItemStack stack) {
        if (!isFilter(stack) || this.filter) {
            return false;
        }
        this.filter = true;
        this.filterItem = stack.copyWithCount(1);
        this.update();
        return true;
    }

    /**
     * Puts ground coffee in the filter and returns how many were taken. More of the same grounds can go in until the
     * first pour, up to {@link PourOver#MAX_GROUNDS}.
     */
    public int addGrounds(ItemStack stack) {
        if (!this.filter || brewable(stack).isEmpty() || this.pours > 0) {
            return 0;
        }
        if (!this.grounds.isEmpty() && !ItemStack.isSameItemSameComponents(stack, this.grounds)) {
            return 0;
        }
        int count = Math.min(stack.getCount(), PourOver.MAX_GROUNDS - this.grounds.getCount());
        if (count <= 0) {
            return 0;
        }
        if (this.grounds.isEmpty()) {
            this.grounds = stack.copyWithCount(count);
        } else {
            this.grounds.grow(count);
        }
        this.update();
        return count;
    }

    /** Whether {@code amount} more pours of water fit: there are grounds to pour on, the carafe isn't full yet and there is room. */
    public boolean canPour(int amount) {
        return !this.grounds.isEmpty() && this.cups == 0 && this.pours + amount <= PourOver.MAX_POURS;
    }

    /** Pours water onto the grounds, starting the brew or adding to it. */
    public boolean pour(int amount) {
        if (amount < 1 || !this.canPour(amount)) {
            return false;
        }
        this.pours += amount;
        this.update();
        return true;
    }

    /** Takes the filter and any grounds in it back out before any water has gone on; empty once it is wet. */
    public List<ItemStack> takeDry() {
        if (!this.isDry()) {
            return List.of();
        }
        List<ItemStack> taken = this.dryContents();
        this.filter = false;
        this.filterItem = ItemStack.EMPTY;
        this.grounds = ItemStack.EMPTY;
        this.update();
        return taken;
    }

    private List<ItemStack> dryContents() {
        List<ItemStack> contents = new ArrayList<>();
        if (!this.filterItem.isEmpty()) {
            contents.add(this.filterItem.copy());
        }
        if (!this.grounds.isEmpty()) {
            contents.add(this.grounds.copy());
        }
        return contents;
    }

    /** Fills one cup from the carafe. The last cup throws away the spent grounds and their filter, ready for the next brew. */
    public Optional<ItemStack> serve() {
        if (this.cups == 0) {
            return Optional.empty();
        }
        ItemStack cup = this.nextCup();
        if (--this.cups == 0) {
            this.filter = false;
            this.filterItem = ItemStack.EMPTY;
            this.grounds = ItemStack.EMPTY;
            this.pours = 0;
            this.ticks = 0;
        }
        this.update();
        return Optional.of(cup);
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return isFilter(stack) || brewable(stack).isPresent() || PourOverBrewerBlock.pours(stack) > 0 || stack.is(ModItems.COFFEE_CUP.get());
    }

    // What a water bottle or bucket leaves behind once poured
    private static ItemStack emptied(ItemStack water) {
        return new ItemStack(water.is(Items.WATER_BUCKET) ? Items.BUCKET : Items.GLASS_BOTTLE);
    }

    // The cup the next serving would fill
    private ItemStack nextCup() {
        ItemStack cup = new ItemStack(ModItems.BREWED_COFFEE.get());
        cup.set(ModDataComponents.BATCH.get(), PourOver.brew(this.ground(), this.grounds.getCount(), this.pours));
        return cup;
    }

    // The same steps as a player's, one item at a time: a filter while the cone is empty, grounds once it is in and before the first pour, water while there is room, and
    // empty cups once the carafe is full. Empty bottles, buckets and filled cups wait in the output for a hopper below.
    @Override
    protected int loadable(ItemStack stack) {
        if (isFilter(stack)) {
            return this.filter ? 0 : Math.min(1, stack.getCount());
        }
        if (brewable(stack).isPresent()) {
            if (!this.filter || this.pours > 0 || (!this.grounds.isEmpty() && !ItemStack.isSameItemSameComponents(stack, this.grounds))) {
                return 0;
            }
            return Math.clamp(PourOver.MAX_GROUNDS - this.grounds.getCount(), 0, stack.getCount());
        }
        int water = PourOverBrewerBlock.pours(stack);
        if (water > 0) {
            if (!this.canPour(water)) {
                return 0;
            }
            return Math.min(Math.min(stack.getCount(), (PourOver.MAX_POURS - this.pours) / water), this.outputRoom(emptied(stack)));
        }
        if (stack.is(ModItems.COFFEE_CUP.get()) && this.cups > 0) {
            return Math.min(Math.min(stack.getCount(), this.cups), this.outputRoom(this.nextCup()));
        }
        return 0;
    }

    @Override
    protected void load(ItemStack stack) {
        if (isFilter(stack)) {
            this.addFilter(stack);
            return;
        }
        if (brewable(stack).isPresent()) {
            this.addGrounds(stack);
            return;
        }
        int water = PourOverBrewerBlock.pours(stack);
        for (int i = 0; i < stack.getCount(); i++) {
            if (water > 0 && this.pour(water)) {
                this.addOutput(emptied(stack));
            } else if (water == 0) {
                this.serve().ifPresent(this::addOutput);
            }
        }
    }

    @Override
    public void tick(Level level, BlockPos pos) {
        this.brew(1);
    }

    /** Lets the water drain for {@code ticks} game ticks. */
    public void brew(int ticks) {
        if (this.stage() != PourOverBrewerBlock.Stage.BREWING) {
            return;
        }
        this.ticks += ticks;
        if (this.ticks >= PourOver.ticks(this.drawdown())) {
            this.cups = PourOver.cups(this.grounds.getCount(), this.pours);
            this.update();
        } else {
            this.setChanged();
            this.showLevel();
        }
    }

    // How high the coffee stands in the carafe: rising in thirds while the water drains through, full once it has
    private int fillLevel() {
        return switch (this.stage()) {
            case BREWING -> Math.clamp((long) (3.0 * this.ticks / Math.max(1, PourOver.ticks(this.drawdown()))), 0, PourOverBrewerBlock.LEVEL_FULL - 1);
            case READY -> PourOverBrewerBlock.LEVEL_FULL;
            default -> 0;
        };
    }

    // Brings the block state's level in line, so players see the carafe fill
    private void showLevel() {
        if (this.level == null) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        if (state.hasProperty(PourOverBrewerBlock.LEVEL) && state.getValue(PourOverBrewerBlock.LEVEL) != this.fillLevel()) {
            this.level.setBlock(this.worldPosition, state.setValue(PourOverBrewerBlock.LEVEL, this.fillLevel()), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void update() {
        super.update();
        this.showLevel();
    }

    @Override
    protected PourOverBrewerBlock.Stage shownContents() {
        return this.stage();
    }

    @Override
    protected EnumProperty<PourOverBrewerBlock.Stage> contentsProperty() {
        return PourOverBrewerBlock.STAGE;
    }

    // Everyone nearby hears the carafe fill, so a player who walked off knows the coffee is ready
    @Override
    protected void contentsChanged(PourOverBrewerBlock.Stage stage) {
        if (stage == PourOverBrewerBlock.Stage.READY) {
            this.level.playSound(null, this.worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6F, 1.3F);
        }
    }

    // A dry filter and its grounds come back out; once water is on them, the brew is lost with the brewer
    @Override
    protected List<ItemStack> spill() {
        List<ItemStack> spilled = this.isDry() ? this.dryContents() : List.of();
        this.filter = false;
        this.filterItem = ItemStack.EMPTY;
        this.grounds = ItemStack.EMPTY;
        return spilled;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NbtOutput output = new NbtOutput(tag, registries);
        if (this.filter) {
            output.putBoolean("filter", true);
            if (!this.filterItem.isEmpty()) {
                output.store("filter_item", ItemStack.CODEC, this.filterItem);
            }
        }
        if (!this.grounds.isEmpty()) {
            output.store("grounds", ItemStack.CODEC, this.grounds);
            output.putInt("pours", this.pours);
            output.putInt("ticks", this.ticks);
            output.putInt("cups", this.cups);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NbtInput input = new NbtInput(tag, registries);
        this.grounds = input.read("grounds", ItemStack.CODEC).filter(stack -> brewable(stack).isPresent() && stack.getCount() <= PourOver.MAX_GROUNDS)
                .orElse(ItemStack.EMPTY);
        boolean loaded = !this.grounds.isEmpty();
        // Grounds saved before filters existed were in a filter all along
        this.filter = loaded || input.getBooleanOr("filter", false);
        this.filterItem = this.filter ? input.read("filter_item", ItemStack.CODEC).filter(PourOverBrewerBlockEntity::isFilter).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        this.pours = loaded ? Math.clamp(input.getIntOr("pours", 0), 0, PourOver.MAX_POURS) : 0;
        this.ticks = loaded ? Math.max(0, input.getIntOr("ticks", 0)) : 0;
        this.cups = loaded && this.pours > 0 ? Math.max(0, input.getIntOr("cups", 0)) : 0;
    }
}
