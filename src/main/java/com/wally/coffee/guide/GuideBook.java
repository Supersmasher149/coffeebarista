package com.wally.coffee.guide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// What the guide book says and shows: data only, so tests can read it and a dedicated server can load it. The screen
// that draws it is client/guide. Text is all in en_us.json; pictures name items, shrubs, effects and drawings by id and
// are drawn from the game's own models and textures, so they follow the game. GuideGameTests crafts every grid shown
// here with the real recipes and checks every id.
public final class GuideBook {
    private static final String KEY = "coffeebarista.guide.";
    public static final String TITLE_KEY = KEY + "contents";

    /** Something a picture shows. */
    public sealed interface Thing {}

    /**
     * An item by id, or any item of a tag as "#id", drawn in turn. A sample after "@" picks a typical stack: a roast
     * ("light", "medium", "dark", "defective") or "water" for a water bottle.
     */
    public record Item(String id, String sample) implements Thing {}

    /** A coffee shrub as it stands in the world. */
    public record Shrub(String species, String stage, String condition) implements Thing {}

    /** A drawing from textures/gui/guide, written by tools/textures/guide.py. */
    public record Art(String name) implements Thing {
        /** The arrow between steps has nothing to say; every other drawing has a name to show on hovering. */
        public boolean named() {
            return !this.name.equals("arrow");
        }

        public String nameKey() {
            return KEY + "art." + this.name;
        }
    }

    /** A status effect, by its vanilla id. */
    public record Effect(String id) implements Thing {}

    /** A picture on a page. */
    public sealed interface Picture {}

    /** Things side by side, wrapping onto more lines if they need to, under an optional caption. */
    public record Row(String caption, boolean large, List<Thing> things) implements Picture {
        public String captionKey() {
            return KEY + "caption." + this.caption;
        }
    }

    /** A crafting grid: {@code width} slots a line, each an item as for {@link Item} or "" for empty. */
    public record Craft(int width, List<String> slots, String result, int count) implements Picture {}

    /** One spread: points on the left page, pictures on the right. A chapter is listed on the contents and has a tab. */
    public record Page(String id, int points, boolean chapter, Thing icon, List<Picture> pictures) {
        public String titleKey() {
            return KEY + this.id + ".title";
        }

        /** The translation key of a point, counting from 1. */
        public String pointKey(int point) {
            return KEY + this.id + "." + point;
        }
    }

    public static final Thing ICON = item("coffeebarista:guide_book");

    private static final Thing ARROW = new Art("arrow");

    /** Every page after the contents, in the order a player meets each step. */
    public static final List<Page> PAGES = List.of(
            chapter("finding", 4, item("coffeebarista:arabica_beans"),
                    large("wild", shrub("arabica", "mature"), shrub("robusta", "mature")),
                    row("beans", item("coffeebarista:arabica_beans"), item("coffeebarista:robusta_beans"))),
            chapter("planting", 4, shrub("arabica", "juvenile"),
                    row("soil", item("minecraft:dirt"), item("minecraft:grass_block"), item("minecraft:farmland")),
                    row("growth", shrub("arabica", "seed"), shrub("arabica", "seedling"), shrub("arabica", "juvenile"),
                            shrub("arabica", "mature"), shrub("arabica", "flowering"), shrub("arabica", "green"),
                            shrub("arabica", "ripe"), shrub("arabica", "overripe")),
                    large("partner", shrub("robusta", "flowering"), shrub("robusta", "flowering"))),
            more("care", 5, item("minecraft:bone_meal"),
                    row("rich", item("minecraft:farmland"), item("minecraft:podzol"), item("minecraft:mud"),
                            item("minecraft:moss_block")),
                    row("care", item("minecraft:potion@water"), item("minecraft:bone_meal"), item("minecraft:shears")),
                    large("condition", shrub("arabica", "mature"), new Shrub("arabica", "mature", "wilting"),
                            new Shrub("arabica", "mature", "diseased"))),
            chapter("harvest", 5, item("coffeebarista:arabica_cherries"),
                    large("", shrub("arabica", "ripe"), ARROW, item("coffeebarista:arabica_cherries")),
                    craft(2, "coffeebarista:arabica_beans", 2, "coffeebarista:arabica_cherries", "minecraft:water_bucket"),
                    row("robusta", item("coffeebarista:robusta_cherries"), ARROW, item("coffeebarista:robusta_beans"))),
            chapter("drying", 4, item("coffeebarista:drying_rack"),
                    craft(3, "coffeebarista:drying_rack", 1,
                            "minecraft:stick", "minecraft:stick", "minecraft:stick",
                            "#minecraft:planks", "#minecraft:planks", "#minecraft:planks",
                            "minecraft:stick", "", "minecraft:stick"),
                    large("", new Art("sun"), item("coffeebarista:drying_rack"), new Art("rain")),
                    row("", item("coffeebarista:arabica_cherries"), ARROW, item("coffeebarista:dried_cherries"))),
            chapter("hulling", 4, item("coffeebarista:dried_cherries"),
                    craft(1, "coffeebarista:green_coffee", 2, "coffeebarista:dried_cherries"),
                    large("", item("coffeebarista:dried_cherries"), ARROW, item("coffeebarista:green_coffee"))),
            chapter("roasting", 5, item("coffeebarista:roasted_coffee@dark"),
                    craft(3, "coffeebarista:roasting_pan", 1,
                            "minecraft:iron_ingot", "", "minecraft:iron_ingot",
                            "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:stick"),
                    large("", item("coffeebarista:green_coffee"), ARROW, item("coffeebarista:roasting_pan"), ARROW,
                            item("coffeebarista:roasted_coffee@medium")),
                    large("heat", item("minecraft:campfire"), item("minecraft:soul_campfire"), item("minecraft:magma_block"))),
            more("roast_levels", 6, item("coffeebarista:roasted_coffee@medium"),
                    row("levels", item("coffeebarista:roasted_coffee@light"), item("coffeebarista:roasted_coffee@medium"),
                            item("coffeebarista:roasted_coffee@dark"), item("coffeebarista:roasted_coffee@defective")),
                    large("speed", item("minecraft:magma_block"), item("minecraft:campfire"), item("minecraft:soul_campfire")),
                    large("scorch", item("minecraft:flint_and_steel"), item("minecraft:lava_bucket"))),
            chapter("grinding", 5, item("coffeebarista:ground_coffee@medium"),
                    craft(3, "coffeebarista:hand_grinder", 1,
                            "", "minecraft:stick", "",
                            "#minecraft:planks", "minecraft:iron_ingot", "#minecraft:planks",
                            "#minecraft:planks", "#minecraft:planks", "#minecraft:planks"),
                    large("", item("coffeebarista:roasted_coffee@medium"), ARROW, item("coffeebarista:hand_grinder"), ARROW,
                            item("coffeebarista:ground_coffee@medium"))),
            chapter("brewing", 6, item("coffeebarista:pour_over_brewer"),
                    craft(3, "coffeebarista:pour_over_brewer", 1,
                            "minecraft:glass", "", "minecraft:glass",
                            "", "#minecraft:planks", "",
                            "minecraft:glass", "minecraft:glass", "minecraft:glass"),
                    craft(3, "coffeebarista:coffee_cup", 3,
                            "minecraft:brick", "", "minecraft:brick",
                            "minecraft:brick", "minecraft:brick", "minecraft:brick"),
                    row("order", item("minecraft:paper"), ARROW, item("coffeebarista:ground_coffee@medium"), ARROW,
                            item("minecraft:potion@water"), ARROW, item("coffeebarista:coffee_cup"))),
            more("balance", 6, item("coffeebarista:brewed_coffee"),
                    row("first", item("coffeebarista:ground_coffee@medium"), item("minecraft:potion@water"), ARROW,
                            item("coffeebarista:brewed_coffee")),
                    large("sour", new Art("grind_coarse"), ARROW, new Art("grind_fine")),
                    large("bitter", new Art("grind_fine"), ARROW, new Art("grind_coarse"))),
            chapter("drinking", 5, item("coffeebarista:brewed_coffee"),
                    large("", item("coffeebarista:brewed_coffee"), ARROW, item("coffeebarista:coffee_cup")),
                    large("good", new Effect("speed"), new Effect("haste")),
                    large("bad", new Effect("hunger"), new Effect("mining_fatigue"), new Effect("slowness"))),
            chapter("loupe", 4, item("coffeebarista:coffee_loupe"),
                    craft(1, "coffeebarista:coffee_loupe", 1, "minecraft:glass_pane", "minecraft:stick"),
                    large("inspect", item("coffeebarista:coffee_loupe"), ARROW, shrub("arabica", "mature")),
                    large("", item("coffeebarista:drying_rack"), item("coffeebarista:roasting_pan"),
                            item("coffeebarista:hand_grinder"), item("coffeebarista:pour_over_brewer"))),
            chapter("automation", 4, item("minecraft:hopper"),
                    large("rack", item("minecraft:hopper"), ARROW, item("coffeebarista:drying_rack"), ARROW, item("minecraft:hopper")),
                    large("grinder", item("coffeebarista:hand_grinder"), ARROW, item("minecraft:hopper"))),
            more("brewer_hoppers", 3, item("minecraft:hopper"),
                    row("order", item("minecraft:paper"), ARROW, item("coffeebarista:ground_coffee@medium"), ARROW,
                            item("minecraft:potion@water"), ARROW, item("coffeebarista:coffee_cup")),
                    row("out", item("coffeebarista:pour_over_brewer"), ARROW, item("minecraft:hopper"), ARROW,
                            item("coffeebarista:brewed_coffee"), item("minecraft:glass_bottle"))),
            chapter("quality", 5, item("minecraft:gold_ingot"),
                    row("chain", item("coffeebarista:arabica_beans"), ARROW, item("coffeebarista:arabica_cherries"), ARROW,
                            item("coffeebarista:dried_cherries"), ARROW, item("coffeebarista:green_coffee"), ARROW,
                            item("coffeebarista:roasted_coffee@medium"), ARROW, item("coffeebarista:ground_coffee@medium"),
                            ARROW, item("coffeebarista:brewed_coffee")),
                    large("grow", item("minecraft:farmland"), item("minecraft:water_bucket"), new Art("sun"))));

    private GuideBook() {}

    /** The pages listed on the contents, each with its index among all pages, the contents being page 0. */
    public static List<Integer> chapters() {
        List<Integer> chapters = new ArrayList<>();
        for (int i = 0; i < PAGES.size(); i++) {
            if (PAGES.get(i).chapter()) {
                chapters.add(i + 1);
            }
        }
        return chapters;
    }

    private static Page chapter(String id, int points, Thing icon, Picture... pictures) {
        return new Page(id, points, true, icon, List.of(pictures));
    }

    private static Page more(String id, int points, Thing icon, Picture... pictures) {
        return new Page(id, points, false, icon, List.of(pictures));
    }

    /** A thing from its spec: an id or "#tag", with an optional "@sample". */
    public static Item item(String spec) {
        int at = spec.indexOf('@');
        return at < 0 ? new Item(spec, "") : new Item(spec.substring(0, at), spec.substring(at + 1));
    }

    private static Shrub shrub(String species, String stage) {
        return new Shrub(species, stage, "healthy");
    }

    private static Row row(String caption, Thing... things) {
        return new Row(caption, false, List.of(things));
    }

    private static Row large(String caption, Thing... things) {
        return new Row(caption, true, List.of(things));
    }

    private static Craft craft(int width, String result, int count, String... slots) {
        return new Craft(width, Arrays.asList(slots), result, count);
    }
}
