package com.wally.coffee.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;

// The tooltip lines of every stage's batch, short and with Shift held, read against the mod's en_us.json
class CoffeeTooltipTest {
    private static final CoffeeBatch DRIED = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.SPECIALTY).withMoisture(14.2);
    // No optional field: a batch as hulling makes it, or as saved before roasting existed
    private static final CoffeeBatch GREEN = new CoffeeBatch(Species.ROBUSTA, FruitGrade.FINE, 11.5, 66.75);
    private static final CoffeeBatch ROASTED = GREEN.withMoisture(1.6).withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42));
    private static final CoffeeBatch GROUND = ROASTED.withGrind(new Grind(GrindSize.MEDIUM, 76.4));
    // A cup brewed before extraction was measured
    private static final CoffeeBatch BREWED = GROUND.withBrew(new Brew(15, 250, 207));
    private static final CoffeeBatch EXTRACTED = BREWED.withExtraction(new Extraction(19.71, 1.183, Flavour.BALANCED));

    enum Stage {
        DRIED_CHERRIES(DRIED, true),
        GREEN_COFFEE(GREEN, false),
        ROASTED_COFFEE(ROASTED, false),
        GROUND_COFFEE(GROUND, false),
        BREWED_BEFORE_EXTRACTION(BREWED, false),
        BREWED_COFFEE(EXTRACTED, false);

        final CoffeeBatch batch;
        final boolean driedCherries;

        Stage(CoffeeBatch batch, boolean driedCherries) {
            this.batch = batch;
            this.driedCherries = driedCherries;
        }
    }

    private static Map<String, String> english;
    private static Language previous;

    @BeforeAll
    static void loadEnglish() throws IOException {
        try (InputStream in = CoffeeTooltipTest.class.getResourceAsStream("/assets/coffeebarista/lang/en_us.json")) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            english = new HashMap<>();
            json.entrySet().forEach(entry -> english.put(entry.getKey(), entry.getValue().getAsString()));
        }
        previous = Language.getInstance();
        Language.inject(new Language() {
            @Override
            public String getOrDefault(String key, String fallback) {
                return english.getOrDefault(key, fallback);
            }

            @Override
            public boolean has(String key) {
                return english.containsKey(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return FormattedCharSequence.EMPTY;
            }
        });
    }

    @AfterAll
    static void restoreLanguage() {
        Language.inject(previous);
    }

    @ParameterizedTest
    @EnumSource(Stage.class)
    void everyLineIsTranslated(Stage stage) {
        for (boolean detailed : new boolean[] {false, true}) {
            List<Component> lines = CoffeeTooltip.lines(stage.batch, stage.driedCherries, detailed);
            assertFalse(lines.isEmpty());
            for (Component line : lines) {
                assertTranslated(line);
                assertFalse(line.getString().contains("%".repeat(2)), line.getString());
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Stage.class)
    void shiftShowsMoreThanTheShortForm(Stage stage) {
        List<String> brief = text(stage.batch, stage.driedCherries, false);
        List<String> detailed = text(stage.batch, stage.driedCherries, true);
        assertEquals("Hold Shift for details", brief.getLast());
        assertFalse(detailed.contains("Hold Shift for details"));
        assertTrue(detailed.size() >= brief.size() - 1, () -> brief + " vs " + detailed);
    }

    @Test
    void driedCherriesShowMoistureAndWhetherTheyCanBeHulled() {
        assertEquals(List.of("Arabica, Specialty grade", "Moisture: 14.2%", "Place in a crafting grid to hull", "Hold Shift for details"),
                text(DRIED, true, false));
        assertEquals("Too wet to hull. Put it back on a drying rack.", text(DRIED.withMoisture(30), true, false).get(2));
    }

    @Test
    void greenCoffeeWithNoOptionalFields() {
        assertEquals(List.of("Robusta, Fine grade", "Moisture: 11.5%", "Hold Shift for details"), text(GREEN, false, false));
        assertEquals(List.of("Robusta, from Fine grade cherries", "Quality: Fine grade (67/100)", "Moisture: 11.5%"), text(GREEN, false, true));
    }

    @Test
    void roastedCoffeeLeadsWithItsRoast() {
        assertEquals(List.of("Medium roast", "Robusta, Fine grade", "Hold Shift for details"), text(ROASTED, false, false));
        assertEquals(List.of("Medium roast", "Robusta, from Fine grade cherries", "Quality: Fine grade (67/100)", "Moisture: 1.6%"),
                text(ROASTED, false, true));
        CoffeeBatch burnt = ROASTED.withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4.5)).adjustQuality(-60);
        assertEquals(List.of("Defective roast (burnt)", "Robusta, Defective grade", "Hold Shift for details"), text(burnt, false, false));
    }

    @Test
    void groundCoffeeShowsGrindSizeAndConsistency() {
        assertEquals(List.of("Medium grind, 76% even", "Medium roast", "Robusta, Fine grade", "Hold Shift for details"),
                text(GROUND, false, false));
        assertEquals("Medium grind, 76% even", text(GROUND, false, true).get(1));
    }

    @Test
    void brewedCoffeeShowsTasteThenStrengthAndYieldWithShift() {
        assertEquals(List.of("Tastes balanced", "Robusta, Fine grade", "Hold Shift for details"), text(EXTRACTED, false, false));
        assertEquals(List.of(
                "Pour-over: 15 g to 250 ml (1:16.7), 3:27",
                "Tastes balanced",
                "Sweet and rounded.",
                "Extraction yield: 19.7% (ideal 18 to 22%)",
                "Strength: 1.18% TDS (ideal 1.15 to 1.45%)",
                "Medium roast",
                "Medium grind, 76% even",
                "Robusta, from Fine grade cherries",
                "Quality: Fine grade (67/100)"), text(EXTRACTED, false, true));
    }

    @Test
    void cupBrewedBeforeExtractionStillHasATooltip() {
        assertEquals(List.of("Robusta, Fine grade", "Hold Shift for details"), text(BREWED, false, false));
        assertEquals("Pour-over: 15 g to 250 ml (1:16.7), 3:27", text(BREWED, false, true).getFirst());
    }

    @ParameterizedTest
    @EnumSource(Flavour.class)
    void everyFlavourHasANote(Flavour flavour) {
        CoffeeBatch cup = BREWED.withExtraction(new Extraction(19.7, 1.18, flavour));
        List<String> lines = text(cup, false, true);
        assertEquals("Tastes " + english.get("coffeebarista.flavour." + flavour.id()), lines.get(1));
        assertEquals(english.get("coffeebarista.flavour.note." + flavour.id()), lines.get(2));
    }

    private static List<String> text(CoffeeBatch batch, boolean driedCherries, boolean detailed) {
        return CoffeeTooltip.lines(batch, driedCherries, detailed).stream().map(Component::getString).toList();
    }

    private static void assertTranslated(Component component) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            assertTrue(english.containsKey(translatable.getKey()), "missing lang entry " + translatable.getKey());
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component argument) {
                    assertTranslated(argument);
                }
            }
        }
        component.getSiblings().forEach(CoffeeTooltipTest::assertTranslated);
    }
}
