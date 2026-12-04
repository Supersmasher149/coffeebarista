package com.wally.coffee.block;

import com.wally.coffee.batch.CoffeeBatches;
import com.wally.coffee.item.CoffeeText;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// Dries whole coffee cherries in the open air. The block state only shows, at a glance, what the lots are doing.
public class DryingRackBlock extends Block implements EntityBlock {
    public static final EnumProperty<Contents> CONTENTS = EnumProperty.create("contents", Contents.class);

    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 10.0);

    public DryingRackBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(CONTENTS, Contents.EMPTY));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DryingRackBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.DRYING_RACK.get()) {
            return null;
        }
        BlockEntityTicker<DryingRackBlockEntity> ticker = DryingRackBlockEntity::serverTick;
        return (BlockEntityTicker<T>) ticker;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONTENTS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        // Let the loupe inspect the lots rather than take one off
        if (stack.is(ModItems.COFFEE_LOUPE.get())) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack && !rack.isFull()
                && CoffeeBatches.fromCherries(stack).isPresent()) {
            if (!level.isClientSide()) {
                stack.consume(rack.add(stack), player);
                level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    // An empty hand takes off a lot that is ready; sneaking takes one off however far it has got
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // The block state is what the client knows, so it decides whether there is anything on the rack
        if (state.getValue(CONTENTS) == Contents.EMPTY) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack) {
            rack.take(player.isSecondaryUseActive()).ifPresentOrElse(taken -> {
                Block.popResource(level, pos, taken);
                level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 0.8F);
            }, () -> rack.driest().ifPresent(lot -> player.sendOverlayMessage(CoffeeText.stillDrying(lot.state()))));
        }
        return InteractionResult.SUCCESS;
    }

    public enum Contents implements StringRepresentable {
        EMPTY, DRYING, READY, MOULDY;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
