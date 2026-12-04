package com.wally.coffee.client;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.sim.batch.CoffeeBatch;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Item model selector {@code coffeebarista:roast_level}: the roast outcome ("light", "medium", "dark" or "defective") of
 * the stack's coffee batch, so roasted coffee looks as dark as it was roasted. Nothing for unroasted coffee.
 */
public record RoastLevelProperty() implements SelectItemModelProperty<String> {
    public static final SelectItemModelProperty.Type<RoastLevelProperty, String> TYPE =
            SelectItemModelProperty.Type.create(MapCodec.unit(new RoastLevelProperty()), Codec.STRING);

    @Override
    public @Nullable String get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed,
            ItemDisplayContext displayContext) {
        CoffeeBatch batch = stack.get(ModDataComponents.BATCH.get());
        return batch == null ? null : batch.roast().map(roast -> roast.outcome().id()).orElse(null);
    }

    @Override
    public SelectItemModelProperty.Type<RoastLevelProperty, String> type() {
        return TYPE;
    }

    @Override
    public Codec<String> valueCodec() {
        return Codec.STRING;
    }
}
