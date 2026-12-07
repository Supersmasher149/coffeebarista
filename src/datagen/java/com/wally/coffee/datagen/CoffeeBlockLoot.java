package com.wally.coffee.datagen;

import java.util.Set;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

// What each block drops when broken: a station drops itself, a coffee plant drops its beans with its genetics.
public final class CoffeeBlockLoot extends BlockLootSubProvider {
    public CoffeeBlockLoot(LootTableSubProvider.Context context) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), context);
    }

    @Override
    protected void generate() {
        this.dropSelf(ModBlocks.DRYING_RACK.get());
        this.dropSelf(ModBlocks.ROASTING_PAN.get());
        this.dropSelf(ModBlocks.HAND_GRINDER.get());
        this.dropSelf(ModBlocks.POUR_OVER_BREWER.get());
        this.dropBeansWithGenetics(ModBlocks.ARABICA_PLANT.get(), ModItems.ARABICA_BEANS.get());
        this.dropBeansWithGenetics(ModBlocks.ROBUSTA_PLANT.get(), ModItems.ROBUSTA_BEANS.get());
    }

    // A broken plant returns its beans, and the genetics component is copied over from the plant's block entity
    private void dropBeansWithGenetics(Block plant, Item beans) {
        this.add(plant, LootTable.lootTable().withPool(this.applyExplosionCondition(plant, LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(beans).apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                        .include(ModDataComponents.GENETICS.get()))))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return BuiltInRegistries.BLOCK.listElements()
                .filter(holder -> holder.key().identifier().getNamespace().equals(CoffeeBarista.MODID))
                .<Block>map(Holder::value).toList();
    }
}
