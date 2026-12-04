package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.plant.PlantCodecs;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CoffeeBarista.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Genetics>> GENETICS = COMPONENTS.registerComponentType("genetics",
            b -> b.persistent(PlantCodecs.GENETICS).networkSynchronized(ByteBufCodecs.fromCodec(PlantCodecs.GENETICS)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FruitGrade>> FRUIT_QUALITY = COMPONENTS.registerComponentType("fruit_quality",
            b -> b.persistent(PlantCodecs.FRUIT_GRADE).networkSynchronized(ByteBufCodecs.fromCodec(PlantCodecs.FRUIT_GRADE)));

    private ModDataComponents() {}

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
