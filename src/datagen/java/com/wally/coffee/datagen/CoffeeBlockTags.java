package com.wally.coffee.datagen;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.data.BlockTagsProvider;

// The mod's block tags (what a plant grows on, what heats a roasting pan) and the vanilla tags its blocks join.
public final class CoffeeBlockTags extends BlockTagsProvider {
    public CoffeeBlockTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, CoffeeBarista.MODID);
    }

    private static ResourceKey<Block>[] keys(Block... blocks) {
        return Arrays.stream(blocks).map(block -> block.builtInRegistryHolder().key()).toArray(ResourceKey[]::new);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        // Soil. Rich soil makes a plant grow faster and poor soil slower; anything in the first tag at all lets it grow.
        this.tag(ModTags.SUPPORTS_COFFEE).add(keys(Blocks.FARMLAND, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT,
                Blocks.PODZOL, Blocks.MUD, Blocks.ROOTED_DIRT, Blocks.MYCELIUM, Blocks.MOSS_BLOCK));
        this.tag(ModTags.RICH_COFFEE_SOIL).add(keys(Blocks.FARMLAND, Blocks.PODZOL, Blocks.MUD, Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK));
        this.tag(ModTags.POOR_COFFEE_SOIL).add(keys(Blocks.COARSE_DIRT, Blocks.MYCELIUM));

        // The heat of the block under a roasting pan
        this.tag(ModTags.LOW_ROASTING_HEAT).add(keys(Blocks.MAGMA_BLOCK));
        this.tag(ModTags.MEDIUM_ROASTING_HEAT).add(keys(Blocks.CAMPFIRE));
        this.tag(ModTags.HIGH_ROASTING_HEAT).add(keys(Blocks.SOUL_CAMPFIRE));
        this.tag(ModTags.SEARING_ROASTING_HEAT).add(keys(Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.LAVA));

        // Vanilla tags
        this.tag(BlockTags.MAINTAINS_FARMLAND).add(keys(ModBlocks.ARABICA_PLANT.get(), ModBlocks.ROBUSTA_PLANT.get()));
        this.tag(BlockTags.MINEABLE_WITH_AXE).add(keys(ModBlocks.DRYING_RACK.get(), ModBlocks.HAND_GRINDER.get()));
        this.tag(BlockTags.MINEABLE_WITH_PICKAXE).add(keys(ModBlocks.ROASTING_PAN.get(), ModBlocks.POUR_OVER_BREWER.get()));
    }
}
