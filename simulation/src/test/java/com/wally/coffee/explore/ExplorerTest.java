package com.wally.coffee.explore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

// The balance explorer is not part of the mod, but it should always build a whole page from the current rules
class ExplorerTest {
    @Test
    void everyChartRendersAndHasWordsToGoWithIt() {
        Set<String> ids = new HashSet<>();
        for (Chart chart : Charts.all()) {
            assertTrue(ids.add(chart.id()), "duplicate chart id " + chart.id());
            assertFalse(chart.title().isBlank(), chart.id());
            assertFalse(chart.caption().isBlank(), chart.id());
            String html = chart.render();
            assertFalse(html.isBlank(), chart.id());
            assertFalse(html.contains("NaN") || html.contains("Infinity"), chart.id() + " drew a non-number");
            assertEquals(count(html, "<svg"), count(html, "</svg>"), chart.id());
        }
    }

    @Test
    void thePageHasASectionForEveryStageAndLoadsNothingFromOutside() {
        String page = Page.render(Charts.all());
        for (Stage stage : Stage.values()) {
            assertTrue(page.contains("id=\"" + stage.name().toLowerCase() + "\""), stage.name());
        }
        assertFalse(page.contains("http://") || page.contains("https://"), "the page must be self-contained");
        assertFalse(page.contains("<script"), "the page needs no scripts");
        assertTrue(List.of("<!DOCTYPE html>").stream().allMatch(page::startsWith));
    }

    private static int count(String text, String part) {
        return text.split(java.util.regex.Pattern.quote(part), -1).length - 1;
    }
}
