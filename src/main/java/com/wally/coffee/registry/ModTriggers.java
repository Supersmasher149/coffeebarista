package com.wally.coffee.registry;

import java.util.function.Supplier;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.advancement.ProcessedCoffeeTrigger;

import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

// Advancement criterion triggers for what vanilla's own triggers cannot see
public final class ModTriggers {
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, CoffeeBarista.MODID);

    public static final Supplier<ProcessedCoffeeTrigger> PROCESSED_COFFEE = TRIGGERS.register("processed_coffee", ProcessedCoffeeTrigger::new);

    private ModTriggers() {}

    public static void register(IEventBus modEventBus) {
        TRIGGERS.register(modEventBus);
    }
}
