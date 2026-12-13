package com.wally.coffee.datagen;

import java.util.concurrent.CompletableFuture;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.IntrinsicHolderTagsProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

// The mod's item tags. A better filter item only needs adding to brew_filters.
public final class CoffeeItemTags extends IntrinsicHolderTagsProvider<Item> {
    public CoffeeItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper files) {
        super(output, Registries.ITEM, lookupProvider, item -> item.builtInRegistryHolder().key(), CoffeeBarista.MODID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        this.tag(ModTags.BREW_FILTERS).add(Items.PAPER);
    }
}
