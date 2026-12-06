package com.wally.coffee.plant;

import com.wally.coffee.registry.ModSpecies;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.wally.coffee.world.BlockShapes;
import com.wally.coffee.world.EnvironmentSampler;
import com.wally.coffee.world.MinecraftRandom;
import java.util.Optional;
import java.util.function.Supplier;

import com.wally.coffee.Config;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTags;
import com.wally.coffee.sim.plant.GrowthSimulator;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.Harvest;
import com.wally.coffee.sim.plant.PlantCondition;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;

// A perennial coffee shrub. The block state only mirrors, for display, what the block entity tracks.
public class CoffeePlantBlock extends BushBlock implements EntityBlock, BonemealableBlock {
    public static final MapCodec<CoffeePlantBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            propertiesCodec(), Codec.STRING.fieldOf("species").xmap(Species::valueOf, Species::name).forGetter(CoffeePlantBlock::species))
            .apply(i, (properties, species) -> new CoffeePlantBlock(properties, species,
                    () -> ModSpecies.of(species).beans().get(), () -> ModSpecies.of(species).cherries().get())));
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    public static final EnumProperty<Condition> CONDITION = EnumProperty.create("condition", Condition.class);

    private static final VoxelShape SEED_SHAPE = BlockShapes.column(8.0, 0.0, 2.0);
    private static final VoxelShape SEEDLING_SHAPE = BlockShapes.column(8.0, 0.0, 6.0);
    private static final VoxelShape JUVENILE_SHAPE = BlockShapes.column(12.0, 0.0, 11.0);
    private static final VoxelShape GROWN_SHAPE = BlockShapes.column(14.0, 0.0, 16.0);

    private final Species species;
    private final Supplier<? extends Item> beans;
    private final Supplier<? extends Item> cherries;

    public CoffeePlantBlock(BlockBehaviour.Properties properties, Species species, Supplier<? extends Item> beans, Supplier<? extends Item> cherries) {
        super(properties);
        this.species = species;
        this.beans = beans;
        this.cherries = cherries;
        this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, Stage.SEED).setValue(CONDITION, Condition.HEALTHY));
    }

    public Species species() {
        return this.species;
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoffeePlantBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, CONDITION);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(STAGE)) {
            case SEED -> SEED_SHAPE;
            case SEEDLING -> SEEDLING_SHAPE;
            case JUVENILE -> JUVENILE_SHAPE;
            default -> GROWN_SHAPE;
        };
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(ModTags.SUPPORTS_COFFEE);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(this.beans.get());
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isAreaLoaded(pos, 5) && level.getBlockEntity(pos) instanceof CoffeePlantBlockEntity entity) {
            GrowthSimulator.step(entity.genetics(), entity.plant(), EnvironmentSampler.sample(level, pos),
                    () -> EnvironmentSampler.pollenDonors(level, pos), new MinecraftRandom(random),
                    Config.DISEASE_ENABLED.getAsBoolean(), Config.GROWTH_SPEED.getAsDouble());
            update(level, pos, entity);
        }
    }

    // Saves the block entity and brings the visible state in line with it
    public static void update(Level level, BlockPos pos, CoffeePlantBlockEntity entity) {
        entity.setChanged();
        BlockState state = level.getBlockState(pos);
        PlantState plant = entity.plant();
        BlockState shown = state.setValue(STAGE, Stage.valueOf(plant.stage.name()))
                .setValue(CONDITION, Condition.valueOf(plant.condition().name()));
        if (shown != state) {
            level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CoffeePlantBlockEntity entity)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        // Let these items act, rather than picking the cherries
        if (stack.is(ModItems.COFFEE_LOUPE.get()) || stack.is(Items.BONE_MEAL)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        if (stack.is(Items.POTION) && potion != null && potion.is(Potions.WATER)) {
            if (!level.isClientSide()) {
                GrowthSimulator.water(entity.plant());
                update(level, pos, entity);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return ItemInteractionResult.SUCCESS;
        }
        // The block state is what the client knows, so it decides whether there is anything to prune
        if (stack.canPerformAction(ItemAbilities.SHEARS_HARVEST) && state.getValue(CONDITION) == Condition.DISEASED) {
            if (!level.isClientSide()) {
                GrowthSimulator.prune(entity.plant());
                update(level, pos, entity);
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                level.playSound(null, pos, SoundEvents.GROWING_PLANT_CROP, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(STAGE).harvestable()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof CoffeePlantBlockEntity entity) {
            Optional<Harvest> harvest = GrowthSimulator.harvest(entity.genetics(), entity.plant(), new MinecraftRandom(serverLevel.getRandom()));
            harvest.ifPresent(picked -> {
                ItemStack stack = new ItemStack(this.cherries.get(), picked.cherries());
                stack.set(ModDataComponents.GENETICS.get(), picked.offspring());
                stack.set(ModDataComponents.FRUIT_QUALITY.get(), picked.grade());
                Block.popResource(level, pos, stack);
                level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 1.0F);
            });
            update(level, pos, entity);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return !state.getValue(STAGE).harvestable();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof CoffeePlantBlockEntity entity) {
            GrowthSimulator.fertilize(entity.genetics(), entity.plant(), EnvironmentSampler.sample(level, pos),
                    () -> EnvironmentSampler.pollenDonors(level, pos),
                    new MinecraftRandom(random));
            update(level, pos, entity);
        }
    }

    public enum Stage implements StringRepresentable {
        SEED, SEEDLING, JUVENILE, MATURE, FLOWERING, GREEN, RIPE, OVERRIPE;

        private final GrowthStage stage = GrowthStage.valueOf(this.name());

        GrowthStage growthStage() {
            return this.stage;
        }

        public boolean harvestable() {
            return this.stage.harvestable();
        }

        @Override
        public String getSerializedName() {
            return this.stage.id();
        }
    }

    public enum Condition implements StringRepresentable {
        HEALTHY, WILTING, DISEASED;

        private final PlantCondition condition = PlantCondition.valueOf(this.name());

        @Override
        public String getSerializedName() {
            return this.condition.id();
        }
    }
}
