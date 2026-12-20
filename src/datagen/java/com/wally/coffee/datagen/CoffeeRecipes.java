package com.wally.coffee.datagen;

import java.util.concurrent.CompletableFuture;

import javax.annotation.Nullable;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.drying.HullingRecipe;
import com.wally.coffee.plant.PulpingRecipe;
import com.wally.coffee.registry.ModItems;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.RecipeUnlockedTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

// Every crafting recipe of the mod, with the recipe book unlock advancement each one earns (recipes/<tab>/<recipe>).
// An unlock is the item a player holds just before needing the recipe. RecipeGameTests checks the result for clashes
// and recipe_book_unlocks_every_recipe checks each unlock.
public final class CoffeeRecipes extends RecipeProvider {
    public CoffeeRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        // The guide is for the start of the game: paper and whatever seed comes to hand, from the first tuft of grass
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.GUIDE_BOOK.get())
                .requires(Items.PAPER)
                .requires(Ingredient.of(Items.WHEAT_SEEDS, ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get()))
                .unlockedBy("has_paper", has(Items.PAPER))
                .save(output);

        // The drying rack is wanted once there are cherries to dry, either species
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.DRYING_RACK.get())
                .define('S', Items.STICK).define('P', ItemTags.PLANKS)
                .pattern("SSS").pattern("PPP").pattern("S S")
                .unlockedBy("has_cherries", hasAny(ModItems.ARABICA_CHERRIES.get(), ModItems.ROBUSTA_CHERRIES.get()))
                .save(output);

        // Hulling is a custom recipe (a lot has to be dry enough), so it has no recipe book entry
        SpecialRecipeBuilder.special(category -> new HullingRecipe(category)).save(output, CoffeeBarista.MODID + ":hulling");

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.ROASTING_PAN.get())
                .define('I', Items.IRON_INGOT).define('S', Items.STICK)
                .pattern("I I").pattern("IIS")
                .unlockedBy("has_green_coffee", has(ModItems.GREEN_COFFEE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.HAND_GRINDER.get())
                .define('S', Items.STICK).define('I', Items.IRON_INGOT).define('P', ItemTags.PLANKS)
                .pattern(" S ").pattern("PIP").pattern("PPP")
                .unlockedBy("has_roasted_coffee", has(ModItems.ROASTED_COFFEE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.POUR_OVER_BREWER.get())
                .define('P', ItemTags.PLANKS).define('G', Items.GLASS)
                .pattern("G G").pattern(" P ").pattern("GGG")
                .unlockedBy("has_ground_coffee", has(ModItems.GROUND_COFFEE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.COFFEE_CUP.get(), 3)
                .define('B', Items.BRICK)
                .pattern("B B").pattern("BBB")
                .unlockedBy("has_ground_coffee", has(ModItems.GROUND_COFFEE.get()))
                .save(output);

        // The loupe is for looking at beans and cherries, so either species of either is the cue
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.COFFEE_LOUPE.get())
                .define('G', Items.GLASS_PANE).define('S', Items.STICK)
                .pattern("G").pattern("S")
                .unlockedBy("has_coffee", hasAny(ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get(),
                        ModItems.ARABICA_CHERRIES.get(), ModItems.ROBUSTA_CHERRIES.get()))
                .save(output);

        // Beans back from cherries with a bucket of water: a pulping recipe, a transmute (so the genetics component carries
        // over) that leaves the bucket full in the grid, so shift-click pulps a whole stack
        new Pulping(ModItems.ARABICA_CHERRIES.get(), Items.WATER_BUCKET, ModItems.ARABICA_BEANS.get(), 2)
                .unlockedBy("has_arabica_cherries", has(ModItems.ARABICA_CHERRIES.get()))
                .save(output, ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, "arabica_beans_from_cherries"));
        new Pulping(ModItems.ROBUSTA_CHERRIES.get(), Items.WATER_BUCKET, ModItems.ROBUSTA_BEANS.get(), 2)
                .unlockedBy("has_robusta_cherries", has(ModItems.ROBUSTA_CHERRIES.get()))
                .save(output, ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, "robusta_beans_from_cherries"));
    }

    // One inventory_changed criterion that any of the items satisfies
    private static Criterion<InventoryChangeTrigger.TriggerInstance> hasAny(ItemLike... items) {
        return inventoryTrigger(ItemPredicate.Builder.item().of(items));
    }

    // No vanilla builder writes the pulping recipe (on master either), so this one writes the recipe and its recipe book
    // unlock the way the vanilla builders do.
    private static final class Pulping implements RecipeBuilder {
        private final Item input;
        private final Item material;
        private final Item result;
        private final int count;
        private final java.util.Map<String, Criterion<?>> criteria = new java.util.LinkedHashMap<>();

        Pulping(Item input, Item material, Item result, int count) {
            this.input = input;
            this.material = material;
            this.result = result;
            this.count = count;
        }

        @Override
        public RecipeBuilder unlockedBy(String name, Criterion<?> criterion) {
            this.criteria.put(name, criterion);
            return this;
        }

        @Override
        public RecipeBuilder group(@Nullable String group) {
            return this;
        }

        @Override
        public Item getResult() {
            return this.result;
        }

        @Override
        public void save(RecipeOutput output, ResourceLocation id) {
            Advancement.Builder advancement = output.advancement()
                    .addCriterion("has_the_recipe", RecipeUnlockedTrigger.unlocked(id))
                    .rewards(AdvancementRewards.Builder.recipe(id))
                    .requirements(AdvancementRequirements.Strategy.OR);
            this.criteria.forEach(advancement::addCriterion);
            PulpingRecipe recipe = new PulpingRecipe(CraftingBookCategory.MISC, Ingredient.of(this.input), Ingredient.of(this.material),
                    new ItemStack(this.result, this.count));
            output.accept(id, recipe, advancement.build(id.withPrefix("recipes/" + RecipeCategory.MISC.getFolderName() + "/")));
        }
    }
}
