package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    public static final TagKey<Block> SUPPORTS_COFFEE = block("supports_coffee");
    public static final TagKey<Block> RICH_COFFEE_SOIL = block("rich_coffee_soil");
    public static final TagKey<Block> POOR_COFFEE_SOIL = block("poor_coffee_soil");

    private ModTags() {}

    private static TagKey<Block> block(String name) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, name));
    }
}
