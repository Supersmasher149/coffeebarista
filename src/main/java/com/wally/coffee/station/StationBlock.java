package com.wally.coffee.station;

import java.util.Optional;

import com.wally.coffee.registry.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

// The block side of a processing station: a block with a contents property that its block entity ticks and mirrors.
// The loupe always reads a station rather than using it, and an empty hand takes off whatever the station holds.
public abstract class StationBlock<C extends Enum<C> & StringRepresentable> extends Block implements EntityBlock {
    protected StationBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** The contents property, which the block state shows. */
    protected abstract EnumProperty<C> contentsProperty();

    /** The contents value for an empty station. */
    protected abstract C emptyContents();

    protected abstract BlockEntityType<? extends StationBlockEntity<C>> blockEntityType();

    /**
     * Handles a stack used on the station, other than the loupe. Return
     * {@link ItemInteractionResult#PASS_TO_DEFAULT_BLOCK_INTERACTION} to fall through to an empty hand.
     */
    protected abstract ItemInteractionResult useStackOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit);

    /** Takes off what the station holds, for an empty hand. Only called when there is something to take. */
    protected abstract void takeOff(ServerLevel level, BlockPos pos, Player player);

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != this.blockEntityType()) {
            return null;
        }
        return (ticking, pos, blockState, entity) -> ((StationBlockEntity<?>) entity).tick(ticking, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(this.contentsProperty());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModItems.COFFEE_LOUPE.get())) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return this.useStackOn(stack, state, level, pos, player, hand, hit);
    }

    // The block state is what the client knows, so it decides whether there is anything to take off. Output left for
    // automation isn't in the block state, but the server hands it out first whatever the client thought.
    // 1.21.1 has no block entity hook for this, so the block hands over what its station holds as it is removed
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StationBlockEntity<?> station) {
            station.preRemoveSideEffects(pos, state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StationBlockEntity<?> station) {
            Optional<ItemStack> output = station.takeOutput();
            if (output.isPresent()) {
                Block.popResource(level, pos, output.get());
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }
        if (state.getValue(this.contentsProperty()) == this.emptyContents()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            this.takeOff(server, pos, player);
        }
        return InteractionResult.SUCCESS;
    }
}
