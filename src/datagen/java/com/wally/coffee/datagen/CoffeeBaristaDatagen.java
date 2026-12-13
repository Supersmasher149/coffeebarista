package com.wally.coffee.datagen;

import java.util.List;
import java.util.Set;

import com.wally.coffee.CoffeeBarista;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.advancements.AdvancementProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.concurrent.CompletableFuture;

// The datagen source set's own entry point, a further @Mod of the same mod id that only dev runs load: ./gradlew runData
// writes the mod's JSON under src/generated/resources, and the released jar has no datagen classes.
@Mod(CoffeeBarista.MODID)
public final class CoffeeBaristaDatagen {
    public CoffeeBaristaDatagen(IEventBus modEventBus) {
        modEventBus.addListener(CoffeeBaristaDatagen::gatherData);
    }

    private static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        CompletableFuture<HolderLookup.Provider> lookup = event.getLookupProvider();
        ExistingFileHelper files = event.getExistingFileHelper();

        generator.addProvider(event.includeServer(), new CoffeeRecipes(output, lookup));
        generator.addProvider(event.includeServer(), new AdvancementProvider(output, lookup, List.of(new CoffeeAdvancements())));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(CoffeeBlockLoot::new, LootContextParamSets.BLOCK)), lookup));
        generator.addProvider(event.includeServer(), new CoffeeBlockTags(output, lookup, files));
        generator.addProvider(event.includeServer(), new CoffeeItemTags(output, lookup, files));
        generator.addProvider(event.includeClient(), new CoffeeBlockModels(output, files));
        generator.addProvider(event.includeClient(), new CoffeeItemModels(output, files));
    }
}
