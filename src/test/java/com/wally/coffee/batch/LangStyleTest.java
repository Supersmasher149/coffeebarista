package com.wally.coffee.batch;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

// CLAUDE.md's "Player-facing text" rules, checked on en_us.json as far as they can be checked mechanically.
// Every failure names the key, the rule and the offending text. This is not a grammar checker: when a rule
// would flag a string that is right, allowlist the key below with a comment saying why.
class LangStyleTest {
    private static final Map<String, String> LANG = new LinkedHashMap<>();

    // Keys that are whole sentences (messages said to the player): they end with a full stop. Everything
    // else (names, tooltips, readout lines, advancement text) does not end with one.
    private static final List<String> SENTENCE_KEYS = List.of(
            "coffeebarista.drying.not_ready", "coffeebarista.drying.too_wet", "coffeebarista.drying.empty",
            "coffeebarista.roast.busy", "coffeebarista.roast.empty",
            "coffeebarista.grind.full", "coffeebarista.grind.busy", "coffeebarista.grind.empty", "coffeebarista.grind.idle",
            "coffeebarista.brew.no_filter", "coffeebarista.brew.has_filter", "coffeebarista.brew.no_grounds",
            "coffeebarista.brew.add_water", "coffeebarista.brew.filter_full", "coffeebarista.brew.wet",
            "coffeebarista.brew.no_room", "coffeebarista.brew.no_room_bucket", "coffeebarista.brew.serve_first",
            "coffeebarista.brew.ready",
            // Flavour notes are full sentences (shown in the detailed tooltip)
            "coffeebarista.flavour.note.sour", "coffeebarista.flavour.note.balanced", "coffeebarista.flavour.note.bitter",
            "coffeebarista.flavour.note.weak", "coffeebarista.flavour.note.strong");

    // Indented on purpose, as continuation lines of the loupe's readout
    private static final Set<String> MAY_START_WITH_SPACES = Set.of("coffeebarista.drying.mouldy", "coffeebarista.drying.eta");

    // Keys whose siblings (same prefix) are interchangeable and so take the same format arguments
    private static final List<String> FAMILIES = List.of(
            "coffeebarista.soil.", "coffeebarista.condition.", "coffeebarista.grade.", "coffeebarista.stage.",
            "coffeebarista.species.", "coffeebarista.flavour.note.", "coffeebarista.roast.outcome.",
            "coffeebarista.roast.defect.", "coffeebarista.roast.phase.", "coffeebarista.drying.status.",
            "coffeebarista.grind.size.");
    // Other keys that stand in for each other, by name
    private static final List<List<String>> PAIRS = List.of(
            List.of("coffeebarista.loupe.above_sea", "coffeebarista.loupe.below_sea"),
            List.of("coffeebarista.brew.no_room", "coffeebarista.brew.no_room_bucket"),
            List.of("coffeebarista.grind.set", "coffeebarista.grind.setting"),
            List.of("coffeebarista.roast.heat.low", "coffeebarista.roast.heat.medium", "coffeebarista.roast.heat.high",
                    "coffeebarista.roast.heat.searing", "coffeebarista.roast.heat.off"));

    // American spellings; the mod is British. Word boundaries, so "mould" and "centre" pass.
    private static final Pattern AMERICAN = Pattern.compile(
            "\\b(colors?|colored|coloring|flavors?|flavored|flavoring|vigor|mold(?:y|s|ed|ing)?|gray|centers?|centered|"
                    + "favorite|odor|behavior|neighbor|harbor|labor|humor|aluminum|defense|caliber|"
                    + "(?:organi|realiz|recogniz|summariz|minimiz|maximiz|caramel?iz)(?:e|es|ed|ing))\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern FORMAT = Pattern.compile("%(?:(\\d+)\\$)?([sd])");
    private static final Pattern NUMBER_THEN_UNIT = Pattern.compile("(?:\\d|%s|%d|%\\d\\$[sd])(g|kg|ml|l|min|s)\\b");
    private static final Pattern SPACE_BEFORE_PERCENT_OR_CELSIUS = Pattern.compile("(?:\\d|%s|%d|%\\d\\$[sd]) (%(?![sd]|\\d\\$)|°C)");
    private static final Pattern MOD_NAME = Pattern.compile("coffee[ -]?barista", Pattern.CASE_INSENSITIVE);
    private static final Set<String> SMALL_WORDS = Set.of("a", "an", "and", "at", "for", "in", "of", "on", "or", "the", "to", "with");

    @BeforeAll
    static void load() throws IOException {
        try (InputStream in = LangStyleTest.class.getResourceAsStream("/assets/coffeebarista/lang/en_us.json")) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            json.entrySet().forEach(entry -> LANG.put(entry.getKey(), entry.getValue().getAsString()));
        }
    }

    private static void check(List<String> problems, String name) {
        assertTrue(problems.isEmpty(), name + ": " + problems.size() + " problem(s)\n" + String.join("\n", problems));
    }

    private static String problem(String key, String rule) {
        return "  " + key + " breaks the rule '" + rule + "': \"" + LANG.get(key) + "\"";
    }

    @Test
    void unitsTakeASpaceExceptPercentAndCelsius() {
        List<String> problems = new ArrayList<>();
        LANG.forEach((key, text) -> {
            // A literal percent is %%, so take those out before looking for a number then a unit
            String plain = text.replace("%%", "%");
            Matcher unit = NUMBER_THEN_UNIT.matcher(plain);
            while (unit.find()) {
                problems.add(problem(key, "units take a space (15 g, 250 ml, 3 min); found '" + unit.group() + "'"));
            }
            Matcher spaced = SPACE_BEFORE_PERCENT_OR_CELSIUS.matcher(plain);
            while (spaced.find()) {
                problems.add(problem(key, "% and °C take no space; found '" + spaced.group() + "'"));
            }
        });
        check(problems, "units");
    }

    @Test
    void percentSignsAreEscapedAndFormatArgumentsWellFormed() {
        List<String> problems = new ArrayList<>();
        LANG.forEach((key, text) -> {
            String rest = text.replace("%%", "");
            rest = FORMAT.matcher(rest).replaceAll("");
            if (rest.contains("%")) {
                problems.add(problem(key, "a literal % is written %% and only %s, %d and %1$s are format arguments"));
            }
            boolean positional = false;
            boolean plain = false;
            Matcher m = FORMAT.matcher(text.replace("%%", ""));
            while (m.find()) {
                if (m.group(1) != null) {
                    positional = true;
                } else {
                    plain = true;
                }
            }
            if (positional && plain) {
                problems.add(problem(key, "do not mix %s and %1$s style arguments in one string"));
            }
        });
        check(problems, "percent signs and format arguments");
    }

    private static int arguments(String key) {
        String text = LANG.get(key).replace("%%", "");
        Matcher m = FORMAT.matcher(text);
        int plain = 0;
        int highest = 0;
        while (m.find()) {
            if (m.group(1) != null) {
                highest = Math.max(highest, Integer.parseInt(m.group(1)));
            } else {
                plain++;
            }
        }
        return Math.max(plain, highest);
    }

    @Test
    void relatedKeysTakeTheSameNumberOfArguments() {
        List<String> problems = new ArrayList<>();
        for (String prefix : FAMILIES) {
            List<String> keys = LANG.keySet().stream().filter(k -> k.startsWith(prefix)).toList();
            if (keys.isEmpty()) {
                problems.add("  family '" + prefix + "' has no keys; update FAMILIES in LangStyleTest");
            }
            compare(problems, keys);
        }
        for (List<String> pair : PAIRS) {
            for (String key : pair) {
                if (!LANG.containsKey(key)) {
                    problems.add("  related key '" + key + "' is missing; update PAIRS in LangStyleTest");
                }
            }
            compare(problems, pair.stream().filter(LANG::containsKey).toList());
        }
        check(problems, "related keys");
    }

    private static void compare(List<String> problems, List<String> keys) {
        for (String key : keys) {
            if (arguments(key) != arguments(keys.get(0))) {
                problems.add(problem(key, "related keys take the same number of format arguments (" + keys.get(0) + " takes "
                        + arguments(keys.get(0)) + ", this takes " + arguments(key) + ")"));
            }
        }
    }

    @Test
    void spellingIsBritish() {
        List<String> problems = new ArrayList<>();
        LANG.forEach((key, text) -> {
            Matcher m = AMERICAN.matcher(text);
            while (m.find()) {
                problems.add(problem(key, "British spelling; found American '" + m.group() + "'"));
            }
        });
        check(problems, "spelling");
    }

    @Test
    void theModIsAlwaysCalledCoffeeBarista() {
        List<String> problems = new ArrayList<>();
        LANG.forEach((key, text) -> {
            Matcher m = MOD_NAME.matcher(text);
            while (m.find()) {
                if (!m.group().equals("CoffeeBarista")) {
                    problems.add(problem(key, "the mod's name is CoffeeBarista; found '" + m.group() + "'"));
                }
            }
        });
        check(problems, "mod name");
    }

    @Test
    void wholeSentencesEndWithAFullStopAndNothingElseDoes() {
        List<String> problems = new ArrayList<>();
        for (String key : SENTENCE_KEYS) {
            if (!LANG.containsKey(key)) {
                problems.add("  sentence key '" + key + "' is missing; update SENTENCE_KEYS in LangStyleTest");
            } else if (!LANG.get(key).endsWith(".")) {
                problems.add(problem(key, "whole sentences end with a full stop"));
            }
        }
        LANG.forEach((key, text) -> {
            if (!SENTENCE_KEYS.contains(key) && text.endsWith(".")) {
                problems.add(problem(key, "readout lines, tooltips, names and advancement text end without a full stop"
                        + " (if this is a whole sentence, add the key to SENTENCE_KEYS)"));
            }
        });
        check(problems, "full stops");
    }

    @Test
    void itemBlockAndAdvancementNamesAreInTitleCase() {
        List<String> problems = new ArrayList<>();
        LANG.forEach((key, text) -> {
            boolean title = key.startsWith("item.coffeebarista.") || key.startsWith("block.coffeebarista.")
                    || key.startsWith("itemGroup.coffeebarista") || (key.startsWith("advancements.") && key.endsWith(".title"));
            if (!title) {
                return;
            }
            String[] words = text.split(" ");
            for (int i = 0; i < words.length; i++) {
                for (String part : words[i].split("-")) {
                    boolean small = i > 0 && SMALL_WORDS.contains(part);
                    if (!part.isEmpty() && !small && !Character.isUpperCase(part.charAt(0))) {
                        problems.add(problem(key, "names are in Title Case; '" + part + "' should start with a capital"));
                    }
                }
            }
        });
        check(problems, "title case");
    }

    @Test
    void noTrailingOrDoubleSpaces() {
        List<String> problems = new ArrayList<>();
        LANG.forEach((key, text) -> {
            if (text.endsWith(" ")) {
                problems.add(problem(key, "no trailing space"));
            }
            if (text.startsWith(" ") && !MAY_START_WITH_SPACES.contains(key)) {
                problems.add(problem(key, "no leading space (allowlist the key if it is an indented readout line)"));
            }
            if (text.stripLeading().contains("  ")) {
                problems.add(problem(key, "no double space"));
            }
            if (text.contains("\t") || text.contains("\n")) {
                problems.add(problem(key, "no tab or line break"));
            }
        });
        check(problems, "spaces");
    }

    // The test's working folder is not the project's, so walk up from the compiled classes to the folder with src/main/java
    private static Path projectDir() throws IOException {
        try {
            Path dir = Path.of(LangStyleTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            while (dir != null && !Files.isDirectory(dir.resolve("src/main/java"))) {
                dir = dir.getParent();
            }
            if (dir == null) {
                throw new IOException("no folder with src/main/java above the test classes");
            }
            return dir;
        } catch (java.net.URISyntaxException e) {
            throw new IOException(e);
        }
    }

    // Every translation key the Java sources spell out exists. A literal ending in a dot is a prefix a key is
    // built from (coffeebarista.stage. + the stage), so it needs at least one key under it.
    @Test
    void everyKeyTheCodeReferencesIsPresent() throws IOException {
        Pattern literal = Pattern.compile("\"((?:(?:item|block)\\.)?coffeebarista\\.[a-z0-9_.]*)\"");
        Set<String> referenced = new TreeSet<>();
        Map<String, Path> where = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(projectDir().resolve("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = literal.matcher(Files.readString(file));
                while (m.find()) {
                    referenced.add(m.group(1));
                    where.putIfAbsent(m.group(1), file);
                }
            }
        }
        assertTrue(!referenced.isEmpty(), "found no translation keys in src/main/java; is the test run from the project folder?");
        List<String> problems = new ArrayList<>();
        for (String key : referenced) {
            boolean found = key.endsWith(".")
                    ? LANG.keySet().stream().anyMatch(k -> k.startsWith(key))
                    : LANG.containsKey(key);
            if (!found) {
                problems.add("  " + where.get(key) + " uses translation key '" + key + "' which en_us.json does not have");
            }
        }
        check(problems, "referenced keys");
    }
}
