package com.wally.coffee.block;

import java.util.List;
import java.util.Optional;

import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

// One pour-over brew at a time: ground coffee in the filter, water poured over it, then cups filled from the carafe.
// Brewing only advances while the block is loaded.
public class PourOverBrewerBlockEntity extends StationBlockEntity<PourOverBrewerBlock.Stage> {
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
        if (this.grounds.isEmpty()) {
            return PourOverBrewerBlock.Stage.EMPTY;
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

    /**
     * Puts ground coffee in the filter and returns how many were taken. More of the same grounds can go in until the
     * first pour, up to {@link PourOver#MAX_GROUNDS}.
     */
    public int addGrounds(ItemStack stack) {
        if (brewable(stack).isEmpty() || this.pours > 0) {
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

    /** Takes the grounds back out before any water has gone on. */
    public Optional<ItemStack> takeGrounds() {
        if (this.grounds.isEmpty() || this.pours > 0) {
            return Optional.empty();
        }
        ItemStack taken = this.grounds.copy();
        this.grounds = ItemStack.EMPTY;
        this.update();
        return Optional.of(taken);
    }

    /** Fills one cup from the carafe. The last cup throws away the spent grounds, ready for the next brew. */
    public Optional<ItemStack> serve() {
        if (this.cups == 0) {
            return Optional.empty();
        }
        ItemStack cup = this.nextCup();
        if (--this.cups == 0) {
            this.grounds = ItemStack.EMPTY;
            this.pours = 0;
            this.ticks = 0;
        }
        this.update();
        return Optional.of(cup);
    }

    @Override
    protected boolean accepts(ItemStack stack) {
        return brewable(stack).isPresent() || PourOverBrewerBlock.pours(stack) > 0 || stack.is(ModItems.COFFEE_CUP.get());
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

    // The same steps as a player's, one item at a time: grounds before the first pour, water while there is room, and
    // empty cups once the carafe is full. Empty bottles, buckets and filled cups wait in the output for a hopper below.
    @Override
    protected int loadable(ItemStack stack) {
        if (brewable(stack).isPresent()) {
            if (this.pours > 0 || (!this.grounds.isEmpty() && !ItemStack.isSameItemSameComponents(stack, this.grounds))) {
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
        }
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

    // Dry grounds come back out; once water is on them, the brew is lost with the brewer
    @Override
    protected List<ItemStack> spill() {
        if (this.grounds.isEmpty() || this.pours > 0) {
            return List.of();
        }
        ItemStack taken = this.grounds;
        this.grounds = ItemStack.EMPTY;
        return List.of(taken);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.grounds.isEmpty()) {
            output.store("grounds", ItemStack.CODEC, this.grounds);
            output.putInt("pours", this.pours);
            output.putInt("ticks", this.ticks);
            output.putInt("cups", this.cups);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.grounds = input.read("grounds", ItemStack.CODEC).filter(stack -> brewable(stack).isPresent() && stack.getCount() <= PourOver.MAX_GROUNDS)
                .orElse(ItemStack.EMPTY);
        boolean loaded = !this.grounds.isEmpty();
        this.pours = loaded ? Math.clamp(input.getIntOr("pours", 0), 0, PourOver.MAX_POURS) : 0;
        this.ticks = loaded ? Math.max(0, input.getIntOr("ticks", 0)) : 0;
        this.cups = loaded && this.pours > 0 ? Math.max(0, input.getIntOr("cups", 0)) : 0;
    }
}
