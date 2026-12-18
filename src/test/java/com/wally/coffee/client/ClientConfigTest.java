package com.wally.coffee.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wally.coffee.Config;

import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

// The display options: a personal client config, off by default, and every option of both configs named in en_us.json
class ClientConfigTest {
    @Test
    void fullTooltipsArePersonalAndOffByDefault() {
        assertEquals(ModConfig.Type.CLIENT, ClientConfig.TYPE, "display options are each player's own");
        assertFalse(ClientConfig.ALWAYS_SHOW_DETAILS.getDefault(), "short tooltips by default");
    }

    @Test
    void shiftShowsDetailsEvenBeforeTheConfigLoads() {
        assertTrue(ClientConfig.showDetails(true));
        assertFalse(ClientConfig.showDetails(false), "an unloaded config reads as the default, short tooltips");
    }

    @Test
    void everyOptionHasAName() throws IOException, IllegalAccessException {
        JsonObject lang;
        try (InputStream in = ClientConfigTest.class.getResourceAsStream("/assets/coffeebarista/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (Class<?> config : List.of(Config.class, ClientConfig.class)) {
            for (Field field : config.getFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.get(null) instanceof ModConfigSpec.ConfigValue<?> value) {
                    checked++;
                    String key = "coffeebarista.configuration." + String.join(".", value.getPath());
                    if (!lang.has(key)) {
                        missing.add(key);
                    }
                }
            }
        }
        assertEquals(3, checked, "found the options");
        assertEquals(List.of(), missing, "config options without a name in en_us.json");
        assertTrue(lang.has("coffeebarista.configuration.section.coffeebarista.client.toml"), "the display section has a name");
    }
}
