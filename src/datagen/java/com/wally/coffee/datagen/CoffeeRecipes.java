package com.wally.coffee.datagen;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.drying.HullingRecipe;
import com.wally.coffee.registry.ModItems;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.data.recipes.TransmuteRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

// Every crafting recipe of the mod, with the recipe book unlock advancement each one earns (recipes/<tab>/<recipe>).
// An unlock is the item a player holds just before needing the recipe. RecipeGameTests checks the result for clashes
// and recipe_book_unlocks_every_recipe checks each unlock.
public final class CoffeeRecipes extends RecipeProvider {
    public CoffeeRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
        super(recipes, advancements, CoffeeBarista.MODID);
    }

    @Override
    protected void buildRecipes() {
        // The guide is for the start of the game: paper and whatever seed comes to hand, from the first tuft of grass
        ShapelessRecipeBuilder.shapeless(this.items, RecipeCategory.MISC, ModItems.GUIDE_BOOK.get())
                .requires(Items.PAPER)
                .requires(Ingredient.of(Items.WHEAT_SEEDS, ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get()))
                .unlockedBy("has_paper", this.has(Items.PAPER))
                .save(this.output);

        // The drying rack is wanted once there are cherries to dry, either species
        ShapedRecipeBuilder.shaped(this.items, RecipeCategory.MISC, ModItems.DRYING_RACK.get())
                .define('S', Items.STICK).define('P', ItemTags.PLANKS)
                .pattern("SSS").pattern("PPP").pattern("S S")
                .unlockedBy("has_cherries", this.hasAny(ModItems.ARABICA_CHERRIES.get(), ModItems.ROBUSTA_CHERRIES.get()))
                .save(this.output);

        // Hulling is a custom recipe (a lot has to be dry enough), so it has no recipe book entry
        SpecialRecipeBuilder.special(HullingRecipe::new).save(this.output, CoffeeBarista.MODID + ":hulling");

        ShapedRecipeBuilder.shaped(this.items, RecipeCategory.MISC, ModItems.ROASTING_PAN.get())
                .define('I', Items.IRON_INGOT).define('S', Items.STICK)
                .pattern("I I").pattern("IIS")
                .unlockedBy("has_green_coffee", this.has(ModItems.GREEN_COFFEE.get()))
                .save(this.output);

        ShapedRecipeBuilder.shaped(this.items, RecipeCategory.MISC, ModItems.HAND_GRINDER.get())
                .define('S', Items.STICK).define('I', Items.IRON_INGOT).define('P', ItemTags.PLANKS)
                .pattern(" S ").pattern("PIP").pattern("PPP")
                .unlockedBy("has_roasted_coffee", this.has(ModItems.ROASTED_COFFEE.get()))
                .save(this.output);

        ShapedRecipeBuilder.shaped(this.items, RecipeCategory.MISC, ModItems.POUR_OVER_BREWER.get())
                .define('P', ItemTags.PLANKS).define('G', Items.GLASS)
                .pattern("G G").pattern(" P ").pattern("GGG")
                .unlockedBy("has_ground_coffee", this.has(ModItems.GROUND_COFFEE.get()))
                .save(this.output);

        ShapedRecipeBuilder.shaped(this.items, RecipeCategory.MISC, ModItems.COFFEE_CUP.get(), 3)
                .define('B', Items.BRICK)
                .pattern("B B").pattern("BBB")
                .unlockedBy("has_ground_coffee", this.has(ModItems.GROUND_COFFEE.get()))
                .save(this.output);

        // The loupe is for looking at beans and cherries, so either species of either is the cue
        ShapedRecipeBuilder.shaped(this.items, RecipeCategory.TOOLS, ModItems.COFFEE_LOUPE.get())
                .define('G', Items.GLASS_PANE).define('S', Items.STICK)
                .pattern("G").pattern("S")
                .unlockedBy("has_coffee", this.hasAny(ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get(),
                        ModItems.ARABICA_CHERRIES.get(), ModItems.ROBUSTA_CHERRIES.get()))
                .save(this.output);

        // Beans back from cherries with a bucket of water: a transmute recipe, so the genetics component carries over
        TransmuteRecipeBuilder.transmute(RecipeCategory.MISC, Ingredient.of(ModItems.ARABICA_CHERRIES.get()),
                        Ingredient.of(Items.WATER_BUCKET), new ItemStackTemplate(ModItems.ARABICA_BEANS.get(), 2))
                .unlockedBy("has_arabica_cherries", this.has(ModItems.ARABICA_CHERRIES.get()))
                .save(this.output, CoffeeBarista.MODID + ":arabica_beans_from_cherries");
        TransmuteRecipeBuilder.transmute(RecipeCategory.MISC, Ingredient.of(ModItems.ROBUSTA_CHERRIES.get()),
                        Ingredient.of(Items.WATER_BUCKET), new ItemStackTemplate(ModItems.ROBUSTA_BEANS.get(), 2))
                .unlockedBy("has_robusta_cherries", this.has(ModItems.ROBUSTA_CHERRIES.get()))
                .save(this.output, CoffeeBarista.MODID + ":robusta_beans_from_cherries");
    }

    // One inventory_changed criterion that any of the items satisfies
    private Criterion<InventoryChangeTrigger.TriggerInstance> hasAny(ItemLike... items) {
        return inventoryTrigger(ItemPredicate.Builder.item().of(this.items, items));
    }
}
