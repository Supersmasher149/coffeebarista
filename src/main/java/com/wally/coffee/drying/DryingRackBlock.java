package com.wally.coffee.drying;

import com.wally.coffee.station.StationBlock;
import com.wally.coffee.batch.CoffeeBatches;
import com.wally.coffee.batch.CoffeeText;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModTriggers;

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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// Dries whole coffee cherries in the open air. The block state only shows, at a glance, what the lots are doing.
public class DryingRackBlock extends StationBlock<DryingRackBlock.Contents> {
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
    protected EnumProperty<Contents> contentsProperty() {
        return CONTENTS;
    }

    @Override
    protected Contents emptyContents() {
        return Contents.EMPTY;
    }

    @Override
    protected BlockEntityType<DryingRackBlockEntity> blockEntityType() {
        return ModBlockEntities.DRYING_RACK.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useStackOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack && !rack.isFull()
                && CoffeeBatches.fromCherries(stack).isPresent()) {
            if (!level.isClientSide()) {
                stack.consume(rack.add(stack), player);
                level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        // Anything else falls through to an empty hand, so this rack also takes off for a held item that is not cherries
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    // Sneaking takes off a lot however far it has got
    @Override
    protected void takeOff(ServerLevel level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack) {
            rack.take(player.isSecondaryUseActive()).ifPresentOrElse(taken -> {
                ModTriggers.PROCESSED_COFFEE.get().trigger(player, taken);
                Block.popResource(level, pos, taken);
                level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 0.8F);
            }, () -> rack.driest().ifPresent(lot -> player.sendOverlayMessage(CoffeeText.stillDrying(lot.state()))));
        }
    }

    public enum Contents implements StringRepresentable {
        EMPTY, DRYING, READY, MOULDY;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
