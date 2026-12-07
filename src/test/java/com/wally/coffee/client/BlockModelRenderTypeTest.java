package com.wally.coffee.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * 1.21.1 takes a block model's render layer from its own {@code render_type}, not from its textures (26.3 looks at the
 * textures). A model whose textures have see-through pixels and no render_type draws them black. This loads every block
 * model of the mod, follows its parents, resolves the textures its elements use, and fails if any has an alpha under 255
 * with no render_type set, or a partly transparent one (alpha between 0 and 255) with anything but translucent.
 */
class BlockModelRenderTypeTest {
    private static final Path ASSETS = assets();
    private static final Path MODELS = ASSETS.resolve("models/block");

    // The mod's assets in the source tree, passed in by build.gradle
    private static Path assets() {
        return Paths.get(System.getProperty("coffee.assets"));
    }

    @Test
    void everyModelWithTransparentTexturesSaysHowToRenderThem() throws IOException {
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.list(MODELS)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String id = "coffeebarista:block/" + file.getFileName().toString().replace(".json", "");
                check(id, problems);
            }
        }
        assertTrue(problems.isEmpty(), "block models need a render_type: " + problems);
    }

    private static void check(String id, List<String> problems) throws IOException {
        Map<String, String> textures = new HashMap<>();
        List<JsonObject> chain = new ArrayList<>();
        String renderType = null;
        for (String current = id; current != null;) {
            JsonObject model = load(current);
            if (model == null) {
                break;
            }
            chain.add(model);
            if (renderType == null && model.has("render_type")) {
                renderType = model.get("render_type").getAsString();
            }
            if (model.has("textures")) {
                for (Map.Entry<String, JsonElement> e : model.getAsJsonObject("textures").entrySet()) {
                    textures.putIfAbsent(e.getKey(), e.getValue().getAsString());
                }
            }
            current = model.has("parent") ? model.get("parent").getAsString() : null;
        }
        // Textures the nearest elements use
        Set<String> used = new HashSet<>();
        for (JsonObject model : chain) {
            if (model.has("elements")) {
                model.getAsJsonArray("elements").forEach(el -> el.getAsJsonObject().getAsJsonObject("faces").entrySet()
                        .forEach(face -> used.add(face.getValue().getAsJsonObject().get("texture").getAsString())));
                break;
            }
        }
        // Vanilla parents (cross, block) are not on the test classpath, so also count every texture the model names
        // for them, other than the particle
        textures.forEach((key, value) -> {
            if (!key.equals("particle")) {
                used.add("#" + key);
            }
        });
        boolean cutout = false;
        boolean translucent = false;
        for (String reference : used) {
            String texture = reference;
            for (int i = 0; i < 8 && texture.startsWith("#"); i++) {
                texture = textures.getOrDefault(texture.substring(1), "");
            }
            BufferedImage image = image(texture);
            if (image == null) {
                continue;
            }
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int alpha = image.getRGB(x, y) >>> 24;
                    cutout |= alpha < 255;
                    translucent |= alpha > 0 && alpha < 255;
                }
            }
        }
        if (translucent && !"minecraft:translucent".equals(renderType)) {
            problems.add(id + " has partly transparent pixels but render_type is " + renderType);
        } else if (cutout && !translucent && renderType == null) {
            problems.add(id + " has clear pixels but no render_type");
        }
    }

    private static JsonObject load(String id) throws IOException {
        String namespace = id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft";
        String path = id.substring(id.indexOf(':') + 1);
        if (namespace.equals("coffeebarista")) {
            Path file = ASSETS.resolve("models/" + path + ".json");
            return Files.exists(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonObject() : null;
        }
        try (InputStream in = BlockModelRenderTypeTest.class.getResourceAsStream("/assets/minecraft/models/" + path + ".json")) {
            return in == null ? null : JsonParser.parseString(new String(in.readAllBytes())).getAsJsonObject();
        }
    }

    private static BufferedImage image(String texture) throws IOException {
        String namespace = texture.contains(":") ? texture.substring(0, texture.indexOf(':')) : "minecraft";
        String path = texture.substring(texture.indexOf(':') + 1);
        if (namespace.equals("coffeebarista")) {
            Path file = ASSETS.resolve("textures/" + path + ".png");
            return Files.exists(file) ? ImageIO.read(file.toFile()) : null;
        }
        try (InputStream in = BlockModelRenderTypeTest.class.getResourceAsStream("/assets/minecraft/textures/" + path + ".png")) {
            return in == null ? null : ImageIO.read(in);
        }
    }
}
