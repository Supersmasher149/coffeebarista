package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    public static final TagKey<Block> SUPPORTS_COFFEE = block("supports_coffee");
    public static final TagKey<Block> RICH_COFFEE_SOIL = block("rich_coffee_soil");
    public static final TagKey<Block> POOR_COFFEE_SOIL = block("poor_coffee_soil");

    // What a roasting pan sitting on the block gets, from gentle to scorching. Blocks with a "lit" property only heat while lit.
    public static final TagKey<Block> LOW_ROASTING_HEAT = block("roasting_heat/low");
    public static final TagKey<Block> MEDIUM_ROASTING_HEAT = block("roasting_heat/medium");
    public static final TagKey<Block> HIGH_ROASTING_HEAT = block("roasting_heat/high");
    public static final TagKey<Block> SEARING_ROASTING_HEAT = block("roasting_heat/searing");

    // What goes in a brewer's carafe cone before the ground coffee. A better filter item only needs adding to this tag.
    public static final TagKey<Item> BREW_FILTERS = item("brew_filters");

    private ModTags() {}

    private static TagKey<Block> block(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, name));
    }

    private static TagKey<Item> item(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, name));
    }
}
