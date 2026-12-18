package com.wally.coffee.roast;

import com.mojang.serialization.MapCodec;
import com.wally.coffee.world.BlockShapes;
import com.wally.coffee.station.StationBlock;
import java.util.Locale;
import java.util.Optional;

import com.wally.coffee.batch.CoffeeBatches;
import com.wally.coffee.registry.ModSpecies;
import com.wally.coffee.registry.ModItems;

import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.sim.roast.RoastBatches;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastPhase;
import com.wally.coffee.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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

// Roasts green coffee over the block below it: a campfire, magma, fire or lava. The beans' colour, smoke and popping
// tell the player when to take them off; the block state carries what the client needs to show them.
public class RoastingPanBlock extends StationBlock<RoastingPanBlock.Contents> {
    public static final MapCodec<RoastingPanBlock> CODEC = simpleCodec(RoastingPanBlock::new);
    public static final EnumProperty<Contents> CONTENTS = EnumProperty.create("contents", Contents.class);

    // The pan itself; the handle sticks out past it
    private static final VoxelShape SHAPE = BlockShapes.column(12.0, 0.0, 3.0);

    public RoastingPanBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(CONTENTS, Contents.EMPTY));
    }

    @Override
    protected MapCodec<? extends RoastingPanBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RoastingPanBlockEntity(pos, state);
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
    protected BlockEntityType<RoastingPanBlockEntity> blockEntityType() {
        return ModBlockEntities.ROASTING_PAN.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useStackOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (RoastingPanBlockEntity.roastable(stack).isPresent()) {
            if (state.getValue(CONTENTS) != Contents.EMPTY) {
                // Already roasting. Holding use repeats every few ticks, so this must not fall through to taking the
                // beans off, or the pan would load and empty itself in turn. More of the same beans still top the charge
                // up before it starts browning, by the same rule a hopper follows.
                if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RoastingPanBlockEntity pan) {
                    int room = pan.loadable(stack);
                    if (room > 0) {
                        pan.load(stack.copyWithCount(room));
                        stack.consume(room, player);
                        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0F, 0.7F);
                    } else {
                        player.displayClientMessage(Component.translatable("coffeebarista.roast.busy"), true);
                    }
                }
                return ItemInteractionResult.CONSUME;
            }
            if (level.getBlockEntity(pos) instanceof RoastingPanBlockEntity pan && !level.isClientSide()) {
                stack.consume(pan.add(stack), player);
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0F, 0.7F);
            }
            return ItemInteractionResult.SUCCESS;
        }
        // Only an empty hand takes the beans off, so a stray click with a tool or block can't end a roast
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // Coffee at the wrong step says where it should go instead, rather than being ignored
        if (!level.isClientSide()) {
            refusal(stack).ifPresent(reason -> player.displayClientMessage(Component.translatable(reason), true));
        }
        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    private static Optional<String> refusal(ItemStack stack) {
        if (stack.is(ModItems.ROASTED_COFFEE.get()) || stack.is(ModItems.GROUND_COFFEE.get())) {
            return Optional.of("coffeebarista.roast.already_roasted");
        }
        if (stack.is(ModItems.GREEN_COFFEE.get())) {
            return Optional.of("coffeebarista.roast.not_green");
        }
        return earlierStep(stack);
    }

    /** Why coffee from before the pan (planting beans or cherries) can't be roasted yet, and what to do with it. */
    public static Optional<String> earlierStep(ItemStack stack) {
        if (ModSpecies.all().stream().anyMatch(entry -> stack.is(entry.beans().get()))) {
            return Optional.of("coffeebarista.roast.planting_beans");
        }
        if (stack.is(ModItems.DRIED_CHERRIES.get())) {
            return Optional.of("coffeebarista.roast.dried_cherries");
        }
        if (CoffeeBatches.fromCherries(stack).isPresent()) {
            return Optional.of("coffeebarista.roast.fresh_cherries");
        }
        return Optional.empty();
    }

    @Override
    protected void takeOff(ServerLevel level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof RoastingPanBlockEntity pan) {
            pan.take().ifPresent(taken -> {
                ModTriggers.PROCESSED_COFFEE.get().trigger(player, taken);
                Block.popResource(level, pos, taken);
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 0.7F);
            });
        }
    }

    // Steam, popping and smoke, only while the pan is over heat
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Contents contents = state.getValue(CONTENTS);
        if (contents == Contents.EMPTY || RoastingPanBlockEntity.heatBelow(level, pos) == RoastHeat.OFF) {
            return;
        }
        switch (contents) {
            case DRYING -> rise(level, pos, random, ParticleTypes.WHITE_SMOKE, 1);
            case BROWNING -> rise(level, pos, random, ParticleTypes.WHITE_SMOKE, 2);
            case FIRST_CRACK -> {
                crack(level, pos, random, 1.0F, 1.6F);
                rise(level, pos, random, ParticleTypes.SMOKE, 1);
            }
            case DEVELOPING -> rise(level, pos, random, ParticleTypes.SMOKE, 2);
            case SECOND_CRACK -> {
                crack(level, pos, random, 0.5F, 2.0F);
                crack(level, pos, random, 0.5F, 2.0F);
                rise(level, pos, random, ParticleTypes.SMOKE, 3);
            }
            case SMOKING -> rise(level, pos, random, ParticleTypes.CAMPFIRE_COSY_SMOKE, 2);
            default -> {}
        }
    }

    private static void rise(Level level, BlockPos pos, RandomSource random, SimpleParticleType particle, int count) {
        for (int i = 0; i < count; i++) {
            double speed = particle == ParticleTypes.CAMPFIRE_COSY_SMOKE ? 0.07 : 0.02;
            level.addParticle(particle, pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.25,
                    pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, speed, 0);
        }
    }

    private static void crack(Level level, BlockPos pos, RandomSource random, float volume, float pitch) {
        if (random.nextBoolean()) {
            level.playLocalSound(pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, volume * (0.6F + random.nextFloat() * 0.4F),
                    pitch + random.nextFloat() * 0.3F, false);
        }
    }

    // What is in the pan, as the player sees it: empty, or the beans' roast phase
    public enum Contents implements StringRepresentable {
        EMPTY, DRYING, BROWNING, FIRST_CRACK, DEVELOPING, SECOND_CRACK, SMOKING;

        static Contents of(RoastingPanBlockEntity pan) {
            if (pan.isEmpty()) {
                return EMPTY;
            }
            RoastPhase phase = pan.roast().phase();
            // Beans that browned and then cooled off the heat stay brown
            if (phase == RoastPhase.DRYING && RoastBatches.started(pan.roast())) {
                return BROWNING;
            }
            return valueOf(phase.name());
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
