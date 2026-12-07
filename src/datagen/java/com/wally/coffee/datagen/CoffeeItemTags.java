package com.wally.coffee.datagen;

import java.util.concurrent.CompletableFuture;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

// The mod's item tags. A better filter item only needs adding to brew_filters.
public final class CoffeeItemTags extends TagsProvider<Item> {
    public CoffeeItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Registries.ITEM, lookupProvider, CoffeeBarista.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        this.tag(ModTags.BREW_FILTERS).add(Items.PAPER.builtInRegistryHolder().key());
    }
}
