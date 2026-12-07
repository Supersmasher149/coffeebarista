package com.wally.coffee.datagen;

import com.wally.coffee.CoffeeBarista;

import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;

// The datagen source set's own entry point, a further @Mod of the same mod id that only dev runs load: ./gradlew runData
// writes the mod's JSON under src/generated/resources, and the released jar has no datagen classes.
// Recipes, advancements and loot tables are datapack registry entries, so they are gathered with the registries; the
// rest (tags, models) are providers of the client data run, which writes both resources and data.
@Mod(CoffeeBarista.MODID)
public final class CoffeeBaristaDatagen {
    public CoffeeBaristaDatagen(IEventBus modEventBus) {
        modEventBus.addListener(CoffeeBaristaDatagen::gatherRegistries);
        modEventBus.addListener(GatherDataEvent.Client.class, CoffeeBaristaDatagen::gatherData);
    }

    private static void gatherRegistries(GatherDataRegistryEntriesEvent event) {
        event.gatherFor(CoffeeBarista.MODID)
                .recipe(CoffeeRecipes::new)
                .advancement(CoffeeAdvancements::new)
                .lootTable(new LootTableProvider.SubProviderEntry(CoffeeBlockLoot::new, LootContextParamSets.BLOCK));
    }

    private static void gatherData(GatherDataEvent.Client event) {
        event.createProvider(CoffeeBlockTags::new);
        event.createProvider(CoffeeItemTags::new);
        event.createProvider(CoffeeModels::new);
    }
}
