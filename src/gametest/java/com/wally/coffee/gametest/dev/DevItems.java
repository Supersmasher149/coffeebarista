package com.wally.coffee.gametest.dev;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModSpecies;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastSimulator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

// What `dev give` knows: the mod's items, and the batch options it builds a stack's coffee batch from. Every batch is
// made through the real CoffeeBatch (`fromCherries`, the `with` methods) and the real grinder and brewer rules, so it is
// always one the game itself could produce.
final class DevItems {
    static final List<String> ROAST_TARGETS = List.of("light", "medium", "dark");

    // The roasts a `roast=` option can name, each with a typical development (see RoastResult#development)
    private static final Map<String, Roast> ROASTS = new LinkedHashMap<>();

    static {
        ROASTS.put("light", new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, 0.5));
        ROASTS.put("medium", new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42));
        ROASTS.put("dark", new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3.2));
        ROASTS.put("underdeveloped", new Roast(RoastOutcome.DEFECTIVE, RoastDefect.UNDERDEVELOPED, 0.1));
        ROASTS.put("baked", new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BAKED, 0.6));
        ROASTS.put("scorched", new Roast(RoastOutcome.DEFECTIVE, RoastDefect.SCORCHED, 1.0));
        ROASTS.put("burnt", new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, RoastSimulator.BURNT_DEVELOPMENT + 0.25));
    }

    // How far along the coffee chain an item is: each stage builds on the one before
    private enum Form { CHERRIES, DRIED, GREEN, ROASTED, GROUND, BREWED }

    private DevItems() {}

    private static Form form(Item item) {
        if (item == ModItems.ARABICA_CHERRIES.get() || item == ModItems.ROBUSTA_CHERRIES.get()) return Form.CHERRIES;
        if (item == ModItems.DRIED_CHERRIES.get()) return Form.DRIED;
        if (item == ModItems.GREEN_COFFEE.get()) return Form.GREEN;
        if (item == ModItems.ROASTED_COFFEE.get()) return Form.ROASTED;
        if (item == ModItems.GROUND_COFFEE.get()) return Form.GROUND;
        if (item == ModItems.BREWED_COFFEE.get()) return Form.BREWED;
        return null;
    }

    /** The mod's items, by their path. */
    static List<String> names() {
        return BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(CoffeeBarista.MODID))
                .map(ResourceLocation::getPath).sorted().toList();
    }

    static Item item(String name) throws CommandSyntaxException {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, name))
                .orElseThrow(() -> DevCommand.error("No item '" + name + "' in the mod. Tab completion lists them."));
    }

    static List<String> optionKeys(String name) {
        Item item;
        try {
            item = item(name);
        } catch (CommandSyntaxException e) {
            return List.of();
        }
        Form form = form(item);
        List<String> keys = new ArrayList<>();
        if (form == null) {
            return keys;
        }
        keys.add("grade");
        if (form != Form.CHERRIES) {
            keys.addAll(List.of("quality", "moisture", "species"));
        }
        if (form.ordinal() >= Form.ROASTED.ordinal()) {
            keys.add("roast");
        }
        if (form.ordinal() >= Form.GROUND.ordinal()) {
            keys.add("grind");
        }
        return keys;
    }

    static List<String> optionValues(String key) {
        return switch (key) {
            case "grade" -> Arrays.stream(FruitGrade.values()).map(FruitGrade::id).toList();
            case "species" -> Arrays.stream(Species.values()).map(species -> species.traits().id()).toList();
            case "roast" -> List.copyOf(ROASTS.keySet());
            case "grind" -> Arrays.stream(GrindSize.values()).map(GrindSize::id).toList();
            case "quality" -> List.of("15", "45", "70", "85", "95");
            case "moisture" -> List.of("1.5", "11", "12", "30", "60");
            default -> List.of();
        };
    }

    static Roast roast(String name) throws CommandSyntaxException {
        Roast roast = ROASTS.get(name.toLowerCase(Locale.ROOT));
        if (roast == null) {
            throw DevCommand.error("Unknown roast '" + name + "'. Use one of " + String.join(", ", ROASTS.keySet()) + ".");
        }
        return roast;
    }

    /** The stack of {@code count} items with the coffee batch the options describe; plain for items that carry none. */
    static ItemStack stack(Item item, String name, int count, String options) throws CommandSyntaxException {
        if (count > new ItemStack(item).getMaxStackSize()) {
            throw DevCommand.error(name + " stacks to " + new ItemStack(item).getMaxStackSize() + ", not " + count + ".");
        }
        Form form = form(item);
        Map<String, String> given = new LinkedHashMap<>();
        for (String option : options.trim().split("\\s+")) {
            if (option.isEmpty()) {
                continue;
            }
            int equals = option.indexOf('=');
            if (equals <= 0 || equals == option.length() - 1) {
                throw DevCommand.error("Options are key=value, such as quality=85. Not '" + option + "'.");
            }
            String key = option.substring(0, equals).toLowerCase(Locale.ROOT);
            if (!optionKeys(name).contains(key)) {
                throw DevCommand.error(name + " has no option '" + key + "'." + (form == null ? " It carries no coffee batch."
                        : " Use " + String.join(", ", optionKeys(name)) + "."));
            }
            given.put(key, option.substring(equals + 1));
        }
        ItemStack stack = new ItemStack(item, count);
        if (form == null) {
            return stack;
        }
        FruitGrade grade = given.containsKey("grade")
                ? DevCommand.parse(FruitGrade.values(), FruitGrade::id, given.get("grade"), "grade") : FruitGrade.STANDARD;
        if (form == Form.CHERRIES) {
            Species species = ModSpecies.ofCherries(stack).orElseThrow();
            stack.set(ModDataComponents.GENETICS.get(), Genetics.defaults(species));
            stack.set(ModDataComponents.FRUIT_QUALITY.get(), grade);
            return stack;
        }
        Species species = given.containsKey("species")
                ? DevCommand.parse(Species.values(), s -> s.traits().id(), given.get("species"), "species") : Species.ARABICA;
        double moisture = number(given, "moisture", form.ordinal() >= Form.ROASTED.ordinal() ? RoastSimulator.DRY_MOISTURE : 11);
        double quality = number(given, "quality", CoffeeBatch.startingQuality(grade));
        CoffeeBatch batch = CoffeeBatch.fromCherries(species, grade).withMoisture(moisture).withQuality(quality);
        if (form.ordinal() >= Form.ROASTED.ordinal()) {
            batch = batch.withRoast(roast(given.getOrDefault("roast", "medium")));
        }
        if (form.ordinal() >= Form.GROUND.ordinal()) {
            batch = HandGrinder.grind(batch, DevCommand.parse(GrindSize.values(), GrindSize::id, given.getOrDefault("grind", "medium"), "grind"));
        }
        if (form == Form.BREWED) {
            batch = PourOver.brew(batch, 1, 1);
        }
        stack.set(ModDataComponents.BATCH.get(), batch);
        return stack;
    }

    private static double number(Map<String, String> given, String key, double fallback) throws CommandSyntaxException {
        if (!given.containsKey(key)) {
            return fallback;
        }
        try {
            double value = Double.parseDouble(given.get(key));
            if (!(value >= CoffeeBatch.MIN_PERCENT && value <= CoffeeBatch.MAX_PERCENT)) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException e) {
            throw DevCommand.error(key + " must be a number from 0 to 100, not '" + given.get(key) + "'.");
        }
    }
}
