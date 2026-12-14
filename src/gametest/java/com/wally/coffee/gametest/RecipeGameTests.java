package com.wally.coffee.gametest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

import static com.wally.coffee.gametest.GameTestSupport.*;

// The recipe clash check: a crafting grid resolves to one recipe, so two recipes a single grid satisfies can never both
// be crafted. Builds grids from every coffeebarista crafting recipe and fails if any other recipe, vanilla's or the
// mod's, matches one too.
final class RecipeGameTests {
    private RecipeGameTests() {}

    // Known clashes, as "recipe|other" in alphabetical order. Each one is a bug waiting for its fix: remove the entry
    // with the fix (known_clashes_still_clash fails once an entry stops clashing, to say so).
    static final Set<String> KNOWN_CLASHES = Set.of();

    static void addTests() {
        test("recipes_do_not_clash", RecipeGameTests::recipesDoNotClash);
        test("clash_detector_finds_a_planted_clash", RecipeGameTests::clashDetectorFindsAPlantedClash);
        test("known_clashes_still_clash", RecipeGameTests::knownClashesStillClash);
        test("hulling_does_not_clash", RecipeGameTests::hullingDoesNotClash);
    }

    // One clash: recipe and other (alphabetical) both match grid
    record Clash(String recipe, String other, String grid) {
        String pair() {
            return recipe + "|" + other;
        }

        @Override
        public String toString() {
            return recipe + " and " + other + " both match " + grid;
        }
    }

    private static void recipesDoNotClash(GameTestHelper helper) {
        List<Clash> unexpected = findClashes(helper.getLevel()).stream().filter(clash -> !KNOWN_CLASHES.contains(clash.pair())).toList();
        helper.assertTrue(unexpected.isEmpty(), "recipes clash: " + unexpected);
        helper.succeed();
    }

    // The detector can't pass by finding nothing: a copy of the cup recipe under another id must be reported
    private static void clashDetectorFindsAPlantedClash(GameTestHelper helper) {
        List<RecipeHolder<?>> recipes = new ArrayList<>(craftingRecipes(helper.getLevel()));
        String cup = CoffeeBarista.MODID + ":coffee_cup";
        String copy = CoffeeBarista.MODID + ":planted_copy";
        RecipeHolder<?> original = recipes.stream().filter(holder -> holder.id().identifier().toString().equals(cup)).findFirst().orElseThrow();
        recipes.add(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, Identifier.parse(copy)), original.value()));
        helper.assertTrue(findClashes(helper.getLevel(), recipes).stream().anyMatch(clash -> clash.pair().equals(cup + "|" + copy)),
                "a recipe sharing the cup's grid is reported");
        helper.succeed();
    }

    // An allowlisted clash that was fixed comes off the list
    private static void knownClashesStillClash(GameTestHelper helper) {
        Set<String> found = new LinkedHashSet<>();
        findClashes(helper.getLevel()).forEach(clash -> found.add(clash.pair()));
        for (String known : KNOWN_CLASHES) {
            helper.assertTrue(found.contains(known), known + " is on the allowlist but no longer clashes: take it off the list");
        }
        helper.succeed();
    }

    // Hulling is a custom recipe, which has no pattern to build grids from; probe it with its one input instead, a hullable
    // lot of dried cherries (the grid has to match it, or the probe checks nothing)
    private static void hullingDoesNotClash(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack dried = new ItemStack(ModItems.DRIED_CHERRIES.get());
        dried.set(ModDataComponents.BATCH.get(), GREEN);
        CraftingInput input = CraftingInput.of(1, 1, List.of(dried));
        List<String> matching = new ArrayList<>();
        for (RecipeHolder<?> holder : craftingRecipes(level)) {
            if (((CraftingRecipe) holder.value()).matches(input, level)) {
                matching.add(holder.id().identifier().toString());
            }
        }
        helper.assertValueEqual(matching, List.of(CoffeeBarista.MODID + ":hulling"), "recipes matching dried cherries alone");
        helper.succeed();
    }

    private static Collection<RecipeHolder<?>> craftingRecipes(Level level) {
        return level.getServer().getRecipeManager().getRecipes().stream().filter(holder -> holder.value() instanceof CraftingRecipe).toList();
    }

    static List<Clash> findClashes(Level level) {
        return findClashes(level, craftingRecipes(level));
    }

    private static List<Clash> findClashes(Level level, Collection<RecipeHolder<?>> all) {
        Map<String, Clash> clashes = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : all) {
            if (!holder.id().identifier().getNamespace().equals(CoffeeBarista.MODID)) {
                continue;
            }
            // A custom recipe (hulling) is not built from ingredients: hullingDoesNotClash probes it instead
            if (holder.value() instanceof CustomRecipe || !(holder.value() instanceof NormalCraftingRecipe recipe)) {
                continue;
            }
            String name = holder.id().identifier().toString();
            for (CraftingInput input : grids(recipe)) {
                String grid = describe(input);
                boolean matchesItself = false;
                for (RecipeHolder<?> other : all) {
                    if (!((CraftingRecipe) other.value()).matches(input, level)) {
                        continue;
                    }
                    String otherName = other.id().identifier().toString();
                    if (otherName.equals(name)) {
                        matchesItself = true;
                    } else {
                        Clash clash = name.compareTo(otherName) < 0 ? new Clash(name, otherName, grid) : new Clash(otherName, name, grid);
                        clashes.putIfAbsent(clash.pair(), clash);
                    }
                }
                if (!matchesItself) {
                    throw new AssertionError("the clash check built a grid " + grid + " that " + name + " itself does not match");
                }
            }
        }
        return List.copyOf(clashes.values());
    }

    // The grids a recipe is made in. A shaped one is placed everywhere it fits in 3x3, plain and mirrored; any other
    // normal recipe (shapeless, transmute) is its ingredients laid in a row, as order doesn't matter to it. A tag
    // ingredient gives variants: its first, last and middle items, and each slot a different one.
    private static List<CraftingInput> grids(NormalCraftingRecipe recipe) {
        Map<String, CraftingInput> grids = new LinkedHashMap<>();
        if (recipe instanceof ShapedRecipe shaped) {
            int width = shaped.getWidth(), height = shaped.getHeight();
            List<Optional<Ingredient>> slots = shaped.getIngredients();
            for (boolean mirrored : new boolean[] {false, true}) {
                for (int top = 0; top + height <= 3; top++) {
                    for (int left = 0; left + width <= 3; left++) {
                        for (int variant = 0; variant < VARIANTS; variant++) {
                            List<ItemStack> items = new ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
                            for (int y = 0; y < height; y++) {
                                for (int x = 0; x < width; x++) {
                                    Optional<Ingredient> slot = slots.get(y * width + (mirrored ? width - 1 - x : x));
                                    if (slot.isPresent()) {
                                        items.set((top + y) * 3 + left + x, pick(slot.get(), variant, y * width + x));
                                    }
                                }
                            }
                            CraftingInput input = CraftingInput.of(3, 3, items);
                            grids.putIfAbsent(top + "," + left + "," + mirrored + "," + describe(input) + "@" + (top * 3 + left), input);
                        }
                    }
                }
            }
        } else {
            List<Ingredient> ingredients = recipe.placementInfo().ingredients();
            for (int variant = 0; variant < VARIANTS; variant++) {
                List<ItemStack> items = new ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
                for (int i = 0; i < ingredients.size(); i++) {
                    items.set(i, pick(ingredients.get(i), variant, i));
                }
                CraftingInput input = CraftingInput.of(3, 3, items);
                grids.putIfAbsent(describe(input), input);
            }
        }
        return List.copyOf(grids.values());
    }

    // Variants: 0 the first item of each ingredient, 1 the last, 2 the middle, 3 each slot a different item
    private static final int VARIANTS = 4;

    private static ItemStack pick(Ingredient ingredient, int variant, int slot) {
        List<Holder<Item>> items = ingredient.items().toList();
        int index = switch (variant) {
            case 0 -> 0;
            case 1 -> items.size() - 1;
            case 2 -> items.size() / 2;
            default -> slot % items.size();
        };
        return new ItemStack(items.get(index));
    }

    // The grid the way a person reads it: "[brick, _, brick / _, brick, _]", empty borders trimmed
    private static String describe(CraftingInput input) {
        StringBuilder text = new StringBuilder("[");
        for (int y = 0; y < input.height(); y++) {
            if (y > 0) {
                text.append(" / ");
            }
            for (int x = 0; x < input.width(); x++) {
                if (x > 0) {
                    text.append(", ");
                }
                ItemStack stack = input.getItem(x, y);
                text.append(stack.isEmpty() ? "_" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
            }
        }
        return text.append("]").toString();
    }
}
