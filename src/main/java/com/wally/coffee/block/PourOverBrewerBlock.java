package com.wally.coffee.block;

import java.util.Locale;

import com.wally.coffee.item.CoffeeText;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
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

// A filter cone over a glass carafe. Ground coffee goes in the filter one dose a click, water bottles (or a bucket, three pours) go over
// it, and once the water has drained through, empty coffee cups are filled from the carafe. An empty hand takes dry
// grounds back out, or says how the brew is going.
public class PourOverBrewerBlock extends StationBlock<PourOverBrewerBlock.Stage> {
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    // A bucket holds three bottles, as in a cauldron
    public static final int POURS_PER_BUCKET = 3;

    private static final VoxelShape SHAPE = Block.column(8.0, 0.0, 11.0);

    public PourOverBrewerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, Stage.EMPTY));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PourOverBrewerBlockEntity(pos, state);
    }

    @Override
    protected EnumProperty<Stage> contentsProperty() {
        return STAGE;
    }

    @Override
    protected Stage emptyContents() {
        return Stage.EMPTY;
    }

    @Override
    protected BlockEntityType<PourOverBrewerBlockEntity> blockEntityType() {
        return ModBlockEntities.POUR_OVER_BREWER.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Pours of water a held item gives: 1 for a water bottle, a bucket's worth for a water bucket, else 0. */
    public static int pours(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) {
            return POURS_PER_BUCKET;
        }
        return stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER) ? 1 : 0;
    }

    @Override
    protected InteractionResult useStackOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        boolean grounds = PourOverBrewerBlockEntity.brewable(stack).isPresent();
        int water = pours(stack);
        boolean cup = stack.is(ModItems.COFFEE_CUP.get());
        // Anything else does its own thing
        if (!grounds && water == 0 && !cup) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel) || !(level.getBlockEntity(pos) instanceof PourOverBrewerBlockEntity brewer)) {
            return InteractionResult.SUCCESS;
        }
        if (grounds) {
            // One dose a click, so the player measures the ratio rather than tipping in a whole stack
            int taken = brewer.addGrounds(stack.copyWithCount(1));
            if (taken > 0) {
                stack.consume(taken, player);
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
            } else {
                player.sendOverlayMessage(Component.translatable(brewer.pours() > 0 ? "coffeebarista.brew.wet" : "coffeebarista.brew.filter_full",
                        PourOver.MAX_GROUNDS));
            }
        } else if (water > 0) {
            if (brewer.pour(water)) {
                ItemStack empty = new ItemStack(stack.is(Items.WATER_BUCKET) ? Items.BUCKET : Items.GLASS_BOTTLE);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, empty));
                SoundEvent sound = stack.is(Items.WATER_BUCKET) ? SoundEvents.BUCKET_EMPTY : SoundEvents.BOTTLE_EMPTY;
                level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                player.sendOverlayMessage(this.cannotPour(brewer, water));
            }
        } else {
            brewer.serve().ifPresentOrElse(coffee -> {
                ModTriggers.PROCESSED_COFFEE.get().trigger(player, coffee);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, coffee));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 0.8F);
            }, () -> player.sendOverlayMessage(status(brewer)));
        }
        // Consumed either way: holding use repeats, and must not fall through to the empty-hand action
        return InteractionResult.SUCCESS;
    }

    private Component cannotPour(PourOverBrewerBlockEntity brewer, int water) {
        return switch (brewer.stage()) {
            case EMPTY -> Component.translatable("coffeebarista.brew.no_grounds");
            case READY -> Component.translatable("coffeebarista.brew.serve_first");
            default -> Component.translatable(water > 1 ? "coffeebarista.brew.no_room_bucket" : "coffeebarista.brew.no_room",
                    PourOver.MAX_POURS);
        };
    }

    // Dry grounds come back out; once wet, an empty hand only says how the brew is going
    @Override
    protected void takeOff(ServerLevel level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof PourOverBrewerBlockEntity brewer) {
            brewer.takeGrounds().ifPresentOrElse(grounds -> {
                Block.popResource(level, pos, grounds);
                level.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F);
            }, () -> player.sendOverlayMessage(status(brewer)));
        }
    }

    // What the brewer is waiting for, in a line
    private static Component status(PourOverBrewerBlockEntity brewer) {
        return switch (brewer.stage()) {
            case EMPTY -> Component.translatable("coffeebarista.brew.no_grounds");
            case GROUNDS -> Component.translatable("coffeebarista.brew.add_water");
            case BREWING -> Component.translatable("coffeebarista.brew.dripping", CoffeeText.clock(brewer.seconds()), CoffeeText.clock(brewer.drawdown()));
            case READY -> Component.translatable("coffeebarista.brew.ready", brewer.cups());
        };
    }

    // Coffee dripping into the carafe while the water drains through
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == Stage.BREWING && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 0.42, pos.getZ() + 0.5, 0, 0, 0);
        }
    }

    // What the brewer shows: an empty cone, grounds in the filter, coffee dripping through, or a full carafe
    public enum Stage implements StringRepresentable {
        EMPTY, GROUNDS, BREWING, READY;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
