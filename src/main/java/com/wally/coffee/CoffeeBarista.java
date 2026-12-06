package com.wally.coffee;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.wally.coffee.gametest.CoffeeGameTests;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModCreativeTabs;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModRecipes;
import com.wally.coffee.registry.ModTriggers;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;

@Mod(CoffeeBarista.MODID)
public class CoffeeBarista {
    /** Matches `mod_id` in gradle.properties and the neoforge.mods.toml template. */
    public static final String MODID = "coffeebarista";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CoffeeBarista(IEventBus modEventBus, ModContainer modContainer) {
        // Registries first, then config. Gametests register themselves on the same bus.
        ModDataComponents.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModItems.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModTriggers.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        CoffeeGameTests.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.LOCAL, Config.SPEC);
    }
}
