package com.wally.coffee.sim.brew;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

/**
 * Pins {@link Extraction} to the numbers it gave when it asked {@link PourOver} for its reference time, across doses,
 * waters, contact times, grinds, roasts and species. The golden file was written from that version; a change to the
 * extraction maths (rather than to where it gets its scale) fails here. Numbers are compared to a tolerance of 1e-9.
 */
class ExtractionPinTest {
    private static final double[] DOSES = {15, 30, 45, 60};
    private static final double[] WATERS = {250, 500, 750, 1000};
    private static final double[] SECONDS = {20, 90, 200, 410, 900};
    private static final double[] CONSISTENCIES = {0, 40, 80, 100};
    private static final Roast[] ROASTS = {
            new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, 0.6),
            new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.4),
            new Roast(RoastOutcome.DARK, RoastDefect.NONE, 2.2),
            new Roast(RoastOutcome.DEFECTIVE, RoastDefect.UNDERDEVELOPED, 0.2),
            new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BAKED, 1.0),
            new Roast(RoastOutcome.DEFECTIVE, RoastDefect.SCORCHED, 1.6),
            new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 3.0)};

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        for (Species species : Species.values()) {
            for (Roast roast : ROASTS) {
                for (GrindSize size : GrindSize.values()) {
                    for (double consistency : CONSISTENCIES) {
                        for (double dose : DOSES) {
                            for (double water : WATERS) {
                                for (double seconds : SECONDS) {
                                    CoffeeBatch cup = CoffeeBatch.fromCherries(species, FruitGrade.FINE)
                                            .withMoisture(1.6).withRoast(roast).withGrind(new Grind(size, consistency))
                                            .withBrew(new Brew(dose, water, seconds));
                                    CoffeeBatch done = Extraction.extract(cup);
                                    Extraction e = done.extraction().orElseThrow();
                                    lines.add(species + " " + roast + " " + size + " " + consistency + " " + dose + " "
                                            + water + " " + seconds + " -> " + e.yield() + " " + e.strength() + " "
                                            + e.flavour() + " " + done.quality());
                                }
                            }
                        }
                    }
                }
            }
        }
        return lines;
    }

    @Test
    void extractionMatchesTheNumbersItGaveBefore() throws IOException {
        String out = System.getenv("EXTRACTION_GOLDEN_OUT");
        if (out != null) {
            Files.write(Path.of(out), lines());
            return;
        }
        List<String> golden;
        try (InputStream in = ExtractionPinTest.class.getResourceAsStream("/brew/extraction_golden.txt")) {
            golden = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
        List<String> now = lines();
        assertEquals(golden.size(), now.size(), "number of cases");
        for (int i = 0; i < golden.size(); i++) {
            assertLine(golden.get(i), now.get(i));
        }
    }

    // The last digits of a double depend on the JVM and CPU (Math.pow and Math.exp are intrinsics), so numbers are
    // compared to a tolerance far below anything the game can show; the case and the flavour must match exactly.
    private static void assertLine(String golden, String now) {
        String[] g = golden.split(" -> ");
        String[] n = now.split(" -> ");
        assertEquals(g[0], n[0], "case");
        String[] gv = g[1].split(" ");
        String[] nv = n[1].split(" ");
        assertEquals(gv[2], nv[2], "flavour for " + g[0]);
        for (int k : new int[] {0, 1, 3}) {
            double expected = Double.parseDouble(gv[k]);
            assertEquals(expected, Double.parseDouble(nv[k]), Math.max(1e-9, Math.abs(expected) * 1e-9),
                    "value " + k + " for " + g[0]);
        }
    }
}
