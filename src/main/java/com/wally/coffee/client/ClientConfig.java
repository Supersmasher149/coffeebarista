package com.wally.coffee.client;

import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

// Personal display options: a CLIENT config (coffeebarista-client.toml in the game's config folder), read only on the
// client and never synced, so each player chooses for themselves. Registered by CoffeeBaristaClient.
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ALWAYS_SHOW_DETAILS = BUILDER
            .comment("Always show the full coffee tooltip, as if Shift were held")
            .define("alwaysShowDetails", false);

    public static final ModConfig.Type TYPE = ModConfig.Type.CLIENT;

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}

    /** Whether a coffee tooltip shows its details: with Shift held, or always when the player chose so. */
    public static boolean showDetails(boolean shiftDown) {
        return shiftDown || (SPEC.isLoaded() && ALWAYS_SHOW_DETAILS.getAsBoolean());
    }
}
