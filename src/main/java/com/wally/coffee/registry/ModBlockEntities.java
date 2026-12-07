package com.wally.coffee.registry;

import java.util.ArrayList;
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

    // Every station's block entity type, so registerCapabilities reaches all of them without a list to keep in step
    private static final List<Supplier<? extends BlockEntityType<? extends StationBlockEntity<?>>>> STATIONS = new ArrayList<>();

    public static final Supplier<BlockEntityType<CoffeePlantBlockEntity>> COFFEE_PLANT = BLOCK_ENTITIES.register("coffee_plant",
            () -> BlockEntityType.Builder.of(CoffeePlantBlockEntity::new,
                    ModSpecies.all().stream().map(entry -> entry.plant().get()).toArray(Block[]::new)).build(null));

    public static final Supplier<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK = station("drying_rack", DryingRackBlockEntity::new, ModBlocks.DRYING_RACK);

    public static final Supplier<BlockEntityType<RoastingPanBlockEntity>> ROASTING_PAN = station("roasting_pan", RoastingPanBlockEntity::new, ModBlocks.ROASTING_PAN);

    public static final Supplier<BlockEntityType<HandGrinderBlockEntity>> HAND_GRINDER = station("hand_grinder", HandGrinderBlockEntity::new, ModBlocks.HAND_GRINDER);

    public static final Supplier<BlockEntityType<PourOverBrewerBlockEntity>> POUR_OVER_BREWER = station("pour_over_brewer", PourOverBrewerBlockEntity::new, ModBlocks.POUR_OVER_BREWER);

    // Registering a station here is the only step: it also gets the item capability in registerCapabilities
    private static <T extends StationBlockEntity<?>> Supplier<BlockEntityType<T>> station(String id,
            BlockEntityType.BlockEntitySupplier<T> factory, Supplier<? extends Block> block) {
        Supplier<BlockEntityType<T>> type = BLOCK_ENTITIES.register(id, () -> BlockEntityType.Builder.of(factory, block.get()).build(null));
        STATIONS.add(type);
        return type;
    }

    private ModBlockEntities() {}

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(ModBlockEntities::registerCapabilities);
    }

    // Hoppers and pipes reach every station through the same item handler, on every side
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Supplier<? extends BlockEntityType<? extends StationBlockEntity<?>>> station : STATIONS) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, station.get(), (entity, side) -> entity.itemHandler());
        }
    }
}
