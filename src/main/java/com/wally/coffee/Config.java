package com.wally.coffee;

import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

// Tuning options for coffee plants. Gameplay rules, so a SERVER config: saved per world in serverconfig/
// (coffeebarista-server.toml), read only by the logical server and synced to clients. Values can be read
// only while a world is loaded.
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue GROWTH_SPEED = BUILDER
            .comment("Multiplier for how fast coffee plants grow")
            .defineInRange("growthSpeedMultiplier", 1.0, 0.1, 10.0);

    public static final ModConfigSpec.BooleanValue DISEASE_ENABLED = BUILDER
            .comment("Whether coffee plants can catch disease")
            .define("diseaseEnabled", true);

    public static final ModConfig.Type TYPE = ModConfig.Type.SERVER;

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
