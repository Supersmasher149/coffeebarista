package com.wally.coffee.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

// A dedicated server has no client classes: common code naming one crashes it. Only the client package and the client's
// entry point may name them (the guide book item reaches its screen through a hook the client fills in).
class ClientCodeStaysOnTheClientTest {
    private static final Pattern CLIENT = Pattern.compile("net\\.minecraft\\.client\\b|net\\.neoforged\\.neoforge\\.client\\b"
            + "|com\\.wally\\.coffee\\.client\\b|com\\.mojang\\.blaze3d\\b|\\bCoffeeBaristaClient\\.");

    @Test
    void commonCodeNamesNoClientClass() throws IOException, java.net.URISyntaxException {
        // The compiled classes are not under the project folder here, so start from build.gradle's coffee.assets
        String assets = System.getProperty("coffee.assets");
        Path dir = assets != null ? Path.of(assets)
                : Path.of(ClientCodeStaysOnTheClientTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        while (dir != null && !Files.isDirectory(dir.resolve("src/main/java"))) {
            dir = dir.getParent();
        }
        Path sources = dir.resolve("src/main/java/com/wally/coffee");
        List<String> problems = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.walk(sources)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Path relative = sources.relativize(file);
                if (relative.startsWith("client") || relative.toString().equals("CoffeeBaristaClient.java")) {
                    continue;
                }
                checked++;
                if (CLIENT.matcher(Files.readString(file).replaceAll("(?s)/\\*.*?\\*/|//[^\n]*", "")).find()) {
                    problems.add(relative.toString());
                }
            }
        }
        assertTrue(checked > 30, "found the common sources");
        assertEquals(List.of(), problems, "common files naming client code");
    }
}
