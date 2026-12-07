package com.wally.coffee.datagen;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.advancement.ProcessedCoffeeTrigger;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModTriggers;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.triggers.ConsumeItemTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.ItemUsedOnLocationTrigger;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.advancements.triggers.RecipeCraftedTrigger;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

// The tutorial: one advancement per stage in a chain, each describing how to do that step (the text is under
// advancements.coffeebarista.* in en_us.json). Earned by doing the step with the real thing, never by being told.
public final class CoffeeAdvancements extends AdvancementSubProvider {
    private final Map<String, AdvancementHolder> made = new HashMap<>();

    public CoffeeAdvancements(BootstrapContext<Advancement> output) {
        super(output);
    }

    @Override
    public void generate() {
        // Earned on joining, so the tab is there from the start
        this.done("root", builder()
                .rootDisplay(ModItems.ARABICA_CHERRIES.get(), title("root"), description("root"),
                        Identifier.withDefaultNamespace("block/jungle_planks"), AdvancementType.TASK, false, false, false)
                .addCriterion("joined", PlayerTrigger.TriggerInstance.tick())
                .save(this.output, id("root")));

        this.done("wild_beans", this.step("wild_beans", "root", ModItems.ARABICA_BEANS.get(), AdvancementType.TASK)
                .addCriterion("beans", this.holds(ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get()))
                .save(this.output, id("wild_beans")));

        this.done("planting", this.step("planting", "wild_beans", ModItems.ROBUSTA_BEANS.get(), AdvancementType.TASK)
                .addCriterion("arabica", ItemUsedOnLocationTrigger.TriggerInstance.placedBlock(this.output.lookup(Registries.BLOCK), ModBlocks.ARABICA_PLANT.get()))
                .addCriterion("robusta", ItemUsedOnLocationTrigger.TriggerInstance.placedBlock(this.output.lookup(Registries.BLOCK), ModBlocks.ROBUSTA_PLANT.get()))
                .requirements(AdvancementRequirements.Strategy.OR)
                .save(this.output, id("planting")));

        this.done("harvest", this.step("harvest", "planting", ModItems.ROBUSTA_CHERRIES.get(), AdvancementType.TASK)
                .addCriterion("cherries", this.holds(ModItems.ARABICA_CHERRIES.get(), ModItems.ROBUSTA_CHERRIES.get()))
                .save(this.output, id("harvest")));

        // The stations award these when they hand over their product (see ProcessedCoffeeTrigger)
        this.done("drying", this.step("drying", "harvest", ModItems.DRYING_RACK.get(), AdvancementType.TASK)
                .addCriterion("dried", processed(ModItems.DRIED_CHERRIES.get()))
                .save(this.output, id("drying")));

        this.done("hulling", this.step("hulling", "drying", ModItems.GREEN_COFFEE.get(), AdvancementType.TASK)
                .addCriterion("hulled", RecipeCraftedTrigger.TriggerInstance.craftedItem(
                        HolderSet.direct(this.output.lookup(Registries.RECIPE).getOrThrow(ResourceKey.create(Registries.RECIPE, Identifier.parse(id("hulling")))))))
                .save(this.output, id("hulling")));

        this.done("roasting", this.step("roasting", "hulling", ModItems.ROASTING_PAN.get(), AdvancementType.TASK)
                .addCriterion("roasted", processed(ModItems.ROASTED_COFFEE.get()))
                .save(this.output, id("roasting")));

        this.done("grinding", this.step("grinding", "roasting", ModItems.HAND_GRINDER.get(), AdvancementType.TASK)
                .addCriterion("ground", processed(ModItems.GROUND_COFFEE.get()))
                .save(this.output, id("grinding")));

        this.done("brewing", this.step("brewing", "grinding", ModItems.POUR_OVER_BREWER.get(), AdvancementType.TASK)
                .addCriterion("brewed", processed(ModItems.BREWED_COFFEE.get()))
                .save(this.output, id("brewing")));

        this.done("drinking", this.step("drinking", "brewing", ModItems.BREWED_COFFEE.get(), AdvancementType.GOAL)
                .addCriterion("drank", ConsumeItemTrigger.TriggerInstance.usedItem(this.output.lookup(Registries.ITEM), ModItems.BREWED_COFFEE.get()))
                .save(this.output, id("drinking")));
    }

    // Advancement.Builder.advancement() is vanilla's own and sends a telemetry event when earned. These are not vanilla's,
    // so they use the plain builder (named for recipe advancements, which is all it is for in vanilla).
    private static Advancement.Builder builder() {
        return Advancement.Builder.recipeAdvancement();
    }

    // Remembers each advancement so the next one can name it as its parent
    private void done(String name, AdvancementHolder holder) {
        this.made.put(name, holder);
    }

    private Advancement.Builder step(String name, String parent, Item icon, AdvancementType frame) {
        return builder()
                .parent(this.made.get(parent))
                .display(icon, title(name), description(name), frame, true, true, false);
    }

    private Criterion<InventoryChangeTrigger.TriggerInstance> holds(ItemLike... items) {
        return InventoryChangeTrigger.TriggerInstance.hasItems(ItemPredicate.Builder.item().of(this.output.lookup(Registries.ITEM), items));
    }

    private Criterion<?> processed(Item product) {
        return ModTriggers.PROCESSED_COFFEE.get().createCriterion(new ProcessedCoffeeTrigger.TriggerInstance(
                Optional.empty(),
                Optional.of(ItemPredicate.Builder.item().of(this.output.lookup(Registries.ITEM), product).build())));
    }

    private static String id(String path) {
        return CoffeeBarista.MODID + ":" + path;
    }

    private static Component title(String name) {
        return Component.translatable("advancements." + CoffeeBarista.MODID + "." + name + ".title");
    }

    private static Component description(String name) {
        return Component.translatable("advancements." + CoffeeBarista.MODID + "." + name + ".description");
    }
}
