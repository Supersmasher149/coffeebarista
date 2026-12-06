package com.wally.coffee.plant;

import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Beans that plant a coffee shrub. A {@link BlockItem} is named after its block on 1.21.1 (26.3 has
 * {@code useItemDescriptionPrefix}), so this names the beans after the item, as {@code item.coffeebarista.arabica_beans}.
 */
public class BeansItem extends BlockItem {
    public BeansItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public String getDescriptionId() {
        return Util.makeDescriptionId("item", BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return this.getDescriptionId();
    }
}
