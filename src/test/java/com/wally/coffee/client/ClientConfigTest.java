package com.wally.coffee.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.Config;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ConfigTracker;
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
    void enabledSettingShowsFullTooltipsAfterReload(@TempDir Path configDir) {
        var container = ModList.get().getModContainerById(CoffeeBarista.MODID).orElseThrow();
        var tracker = new ConfigTracker();
        tracker.registerConfig(ClientConfig.TYPE, ClientConfig.SPEC, container);
        try {
            tracker.loadConfigs(ClientConfig.TYPE, configDir);
            assertFalse(ClientConfig.showDetails(false));
            ClientConfig.ALWAYS_SHOW_DETAILS.set(true);
            ClientConfig.SPEC.save();
            tracker.unloadConfigs(ClientConfig.TYPE);
            tracker.loadConfigs(ClientConfig.TYPE, configDir);

            var batch = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.STANDARD);
            var keys = CoffeeTooltip.lines(batch, false, ClientConfig.showDetails(false)).stream()
                    .map(line -> ((TranslatableContents) line.getContents()).getKey()).toList();
            assertTrue(keys.contains("coffeebarista.batch.quality"), "full details without Shift");
            assertFalse(keys.contains("coffeebarista.tooltip.more"), "no Shift hint");
        } finally {
            tracker.unloadConfigs(ClientConfig.TYPE);
        }
    }

    @Test
    void everyOptionHasAName() throws IOException {
        JsonObject lang;
        try (InputStream in = ClientConfigTest.class.getResourceAsStream("/assets/coffeebarista/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        List<String> missing = new ArrayList<>();
        for (ModConfigSpec spec : List.of(Config.SPEC, ClientConfig.SPEC)) {
            findMissingNames(spec.getValues(), lang, missing);
        }
        assertEquals(List.of(), missing, "config options without a name in en_us.json");
        assertTrue(lang.has("coffeebarista.configuration.section.coffeebarista.client.toml"), "the display section has a name");
        assertTrue(lang.has("coffeebarista.configuration.alwaysShowDetails.tooltip"), "the display option has a tooltip");
    }

    private static void findMissingNames(UnmodifiableConfig values, JsonObject lang, List<String> missing) {
        for (Object entry : values.valueMap().values()) {
            if (entry instanceof ModConfigSpec.ConfigValue<?> value) {
                String key = "coffeebarista.configuration." + String.join(".", value.getPath());
                if (!lang.has(key)) {
                    missing.add(key);
                }
            } else if (entry instanceof UnmodifiableConfig section) {
                findMissingNames(section, lang, missing);
            }
        }
    }
}
