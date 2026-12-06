package com.wally.coffee.registry;

import java.util.List;
import java.util.function.Supplier;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.grind.HandGrinderBlockEntity;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.station.StationBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CoffeeBarista.MODID);

    public static final Supplier<BlockEntityType<CoffeePlantBlockEntity>> COFFEE_PLANT = BLOCK_ENTITIES.register("coffee_plant",
            () -> new BlockEntityType<>(CoffeePlantBlockEntity::new,
                    ModSpecies.all().stream().map(entry -> entry.plant().get()).toArray(Block[]::new)));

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
        modEventBus.addListener(ModBlockEntities::registerCapabilities);
    }

    // Hoppers and pipes reach every station through the same item handler, on every side
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Supplier<? extends BlockEntityType<? extends StationBlockEntity<?>>> station : List.of(DRYING_RACK, ROASTING_PAN, HAND_GRINDER, POUR_OVER_BREWER)) {
            event.registerBlockEntity(Capabilities.Item.BLOCK, station.get(), (entity, side) -> entity.itemHandler());
        }
    }
}
