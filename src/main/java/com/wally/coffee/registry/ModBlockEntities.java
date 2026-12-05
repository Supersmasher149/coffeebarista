package com.wally.coffee.registry;

import java.util.function.Supplier;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.block.CoffeePlantBlockEntity;
import com.wally.coffee.block.DryingRackBlockEntity;
import com.wally.coffee.block.HandGrinderBlockEntity;
import com.wally.coffee.block.PourOverBrewerBlockEntity;
import com.wally.coffee.block.RoastingPanBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CoffeeBarista.MODID);

    public static final Supplier<BlockEntityType<CoffeePlantBlockEntity>> COFFEE_PLANT = BLOCK_ENTITIES.register("coffee_plant",
            () -> new BlockEntityType<>(CoffeePlantBlockEntity::new, ModBlocks.ARABICA_PLANT.get(), ModBlocks.ROBUSTA_PLANT.get()));

    public static final Supplier<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK = BLOCK_ENTITIES.register("drying_rack",
            () -> new BlockEntityType<>(DryingRackBlockEntity::new, ModBlocks.DRYING_RACK.get()));

    public static final Supplier<BlockEntityType<RoastingPanBlockEntity>> ROASTING_PAN = BLOCK_ENTITIES.register("roasting_pan",
            () -> new BlockEntityType<>(RoastingPanBlockEntity::new, ModBlocks.ROASTING_PAN.get()));

    public static final Supplier<BlockEntityType<HandGrinderBlockEntity>> HAND_GRINDER = BLOCK_ENTITIES.register("hand_grinder",
            () -> new BlockEntityType<>(HandGrinderBlockEntity::new, ModBlocks.HAND_GRINDER.get()));

    public static final Supplier<BlockEntityType<PourOverBrewerBlockEntity>> POUR_OVER_BREWER = BLOCK_ENTITIES.register("pour_over_brewer",
            () -> new BlockEntityType<>(PourOverBrewerBlockEntity::new, ModBlocks.POUR_OVER_BREWER.get()));

    private ModBlockEntities() {}

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
    }
}
