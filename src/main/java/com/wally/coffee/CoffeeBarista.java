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

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(CoffeeBarista.MODID)
public class CoffeeBarista {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "coffeebarista";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public CoffeeBarista(IEventBus modEventBus, ModContainer modContainer) {
        // Register the mod's blocks, items and creative tabs
        ModDataComponents.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModItems.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModTriggers.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        CoffeeGameTests.register(modEventBus);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.LOCAL, Config.SPEC);
    }
}
