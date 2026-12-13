package com.wally.coffee.explore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes the balance explorer page. Usage: {@code Explorer <output directory>}. */
public final class Explorer {
    private Explorer() {}

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "build/explore");
        Files.createDirectories(dir);
        Path index = dir.resolve("index.html");
        Files.writeString(index, Page.render(Charts.all()), StandardCharsets.UTF_8);
        System.out.println("Wrote " + index.toAbsolutePath());
    }
}
