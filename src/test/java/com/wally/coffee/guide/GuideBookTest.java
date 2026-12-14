package com.wally.coffee.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

// The guide book's page data against the mod's resources. GuideGameTests checks the ids and recipes with the game's
// registries, and GuideLayoutTest where everything goes.
class GuideBookTest {
    @Test
    void everyKeyThePagesNeedExistsAndNoneAreLeftOver() throws IOException {
        Set<String> used = new TreeSet<>(Set.of(GuideBook.TITLE_KEY));
        for (GuideBook.Page page : GuideBook.PAGES) {
            used.add(page.titleKey());
            for (int point = 1; point <= page.points(); point++) {
                used.add(page.pointKey(point));
            }
            for (GuideBook.Picture picture : page.pictures()) {
                if (picture instanceof GuideBook.Row row) {
                    if (!row.caption().isEmpty()) {
                        used.add(row.captionKey());
                    }
                    for (GuideBook.Thing thing : row.things()) {
                        if (thing instanceof GuideBook.Art art && art.named()) {
                            used.add(art.nameKey());
                        }
                    }
                }
            }
        }
        try (InputStream in = GuideBookTest.class.getResourceAsStream("/assets/coffeebarista/lang/en_us.json")) {
            var english = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Set<String> written = new TreeSet<>(english.keySet().stream().filter(k -> k.startsWith("coffeebarista.guide.")).toList());
            assertEquals(used, written, "the guide's pages and its coffeebarista.guide.* keys");
        }
    }

    @Test
    void everyPageHasAPictureAndEveryDrawingItsTexture() {
        for (GuideBook.Page page : GuideBook.PAGES) {
            assertNotNull(page.icon(), page.id() + " has a heading icon");
            assertFalse(page.pictures().isEmpty(), page.id() + " has a picture");
            for (GuideBook.Picture picture : page.pictures()) {
                if (picture instanceof GuideBook.Row row) {
                    for (GuideBook.Thing thing : row.things()) {
                        if (thing instanceof GuideBook.Art art) {
                            assertNotNull(GuideBookTest.class.getResource("/assets/coffeebarista/textures/gui/guide/" + art.name() + ".png"),
                                    "texture for " + art.name());
                        }
                    }
                }
            }
        }
    }
}
