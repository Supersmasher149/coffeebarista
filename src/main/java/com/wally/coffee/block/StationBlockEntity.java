package com.wally.coffee.block;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

// What every processing station shares: it ticks while loaded, shows what it holds in its block state, and spills
// what it holds when it is broken. A station supplies its own rules, saving and contents.
public abstract class StationBlockEntity<C extends Enum<C> & StringRepresentable> extends BlockEntity {
    protected StationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** One game tick of work. The station's block ticker calls this only while the chunk is loaded, so it pauses otherwise. */
    public abstract void tick(Level level, BlockPos pos);

    /** The contents property on the station's block, which the block state mirrors. */
    protected abstract EnumProperty<C> contentsProperty();

    /** What the block state should show for what the station holds now. */
    protected abstract C shownContents();

    /** Takes out everything the station holds, for dropping when the block is broken. */
    protected abstract List<ItemStack> spill();

    /** Called when the block state's contents actually change, after they have been set. */
    protected void contentsChanged(C contents) {}

    // Saves, and brings the block state's contents in line with what the station holds
    protected void update() {
        this.setChanged();
        if (this.level == null) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        EnumProperty<C> property = this.contentsProperty();
        if (state.hasProperty(property)) {
            C contents = this.shownContents();
            BlockState shown = state.setValue(property, contents);
            if (shown != state) {
                this.level.setBlock(this.worldPosition, shown, Block.UPDATE_CLIENTS);
                this.contentsChanged(contents);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            this.spill().forEach(stack -> Block.popResource(this.level, pos, stack));
        }
    }
}
