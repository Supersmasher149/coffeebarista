package com.wally.coffee.grind;

import java.util.Locale;
import java.util.Optional;

import com.wally.coffee.batch.CoffeeText;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTriggers;
import com.wally.coffee.sim.grind.GrindSize;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

// A box mill with a crank on top. Roasted coffee goes in the hopper, an empty hand turns the crank (holding use keeps
// turning), and the grounds drop out of the drawer at the front once the load is through. Sneaking with an empty hand
// takes the beans back out, or, when the grinder is empty, moves the adjuster to the next grind size.
public class HandGrinderBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Setting> GRIND = EnumProperty.create("grind", Setting.class);
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");

    // The box and the hopper bowl on top of it; the crank turns above
    private static final VoxelShape SHAPE = Block.column(8.0, 0.0, 9.0);

    public HandGrinderBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(GRIND, Setting.MEDIUM)
                .setValue(LOADED, false));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HandGrinderBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GRIND, LOADED);
    }

    // The drawer faces the player who placed it
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        // Anything but roasted coffee, the loupe included, is left to do its own thing, so a stray click with a tool
        // never turns the crank
        if (HandGrinderBlockEntity.grindable(stack).isEmpty()) {
            // Coffee at the wrong step says where it should go instead, rather than being ignored
            if (!level.isClientSide()) {
                refusal(stack).ifPresent(player::sendOverlayMessage);
            }
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof HandGrinderBlockEntity grinder) {
            int taken = grinder.add(stack);
            if (taken > 0) {
                stack.consume(taken, player);
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0F, 1.2F);
            } else {
                boolean full = grinder.turns() == 0 && ItemStack.isSameItemSameComponents(stack, grinder.beans());
                player.sendOverlayMessage(Component.translatable(full ? "coffeebarista.grind.full" : "coffeebarista.grind.busy",
                        HandGrinderBlockEntity.LOAD_SIZE));
            }
        }
        // Consumed either way: holding use repeats, and must not fall through to turning the crank
        return InteractionResult.SUCCESS;
    }

    private static Optional<Component> refusal(ItemStack stack) {
        if (stack.is(ModItems.GROUND_COFFEE.get())) {
            return Optional.of(Component.translatable("coffeebarista.grind.already_ground"));
        }
        if (stack.is(ModItems.GREEN_COFFEE.get())) {
            return Optional.of(Component.translatable("coffeebarista.grind.not_roasted"));
        }
        return CoffeeText.beforeRoastingHint(stack);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof HandGrinderBlockEntity grinder)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            if (grinder.isEmpty()) {
                Setting next = state.getValue(GRIND).next();
                level.setBlock(pos, state.setValue(GRIND, next), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, 1.4F);
                player.sendOverlayMessage(Component.translatable("coffeebarista.grind.set", CoffeeText.grindSize(next.size())));
            } else {
                grinder.take().ifPresent(beans -> {
                    Block.popResource(level, pos, beans);
                    level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 1.2F);
                });
            }
            return InteractionResult.SUCCESS;
        }
        if (grinder.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("coffeebarista.grind.idle", CoffeeText.grindSize(grinder.setting())));
            return InteractionResult.SUCCESS;
        }
        ItemStack beans = grinder.beans();
        int needed = grinder.turnsNeeded();
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 1.5F + level.getRandom().nextFloat() * 0.3F);
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, beans.getItem()),
                pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 2, 0.12, 0.05, 0.12, 0.02);
        grinder.crank().ifPresentOrElse(ground -> {
            ModTriggers.PROCESSED_COFFEE.get().trigger(player, ground);
            ItemStack left = intoBelow(server, pos, ground);
            if (!left.isEmpty()) {
                Block.popResourceFromFace(level, pos, state.getValue(FACING), left);
            }
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
            player.sendOverlayMessage(Component.translatable("coffeebarista.grind.done", CoffeeText.grindSize(grinder.setting())));
        }, () -> player.sendOverlayMessage(Component.translatable("coffeebarista.grind.progress", grinder.turns(), needed)));
        return InteractionResult.SUCCESS;
    }

    // A hopper, chest or pipe under the grinder catches the grounds; what it can't take falls out of the drawer
    private static ItemStack intoBelow(ServerLevel level, BlockPos pos, ItemStack ground) {
        ResourceHandler<ItemResource> below = level.getCapability(Capabilities.Item.BLOCK, pos.below(), Direction.UP);
        if (below == null) {
            return ground;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int caught = below.insert(ItemResource.of(ground), ground.getCount(), transaction);
            transaction.commit();
            return ground.copyWithCount(ground.getCount() - caught);
        }
    }

    // The adjuster's positions, as block state values
    public enum Setting implements StringRepresentable {
        COARSE, MEDIUM, FINE;

        public GrindSize size() {
            return GrindSize.valueOf(this.name());
        }

        public static Setting of(GrindSize size) {
            return valueOf(size.name());
        }

        public Setting next() {
            return of(this.size().next());
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
