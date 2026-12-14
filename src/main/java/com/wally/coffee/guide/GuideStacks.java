package com.wally.coffee.guide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.wally.coffee.registry.ModCreativeTabs;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

// The real stacks a guide picture stands for
public final class GuideStacks {
    private GuideStacks() {}

    /** One stack for an item, several for a tag; empty if nothing has that id. */
    public static List<ItemStack> of(GuideBook.Item item) {
        if (item.id().startsWith("#")) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(item.id().substring(1)));
            List<ItemStack> stacks = new ArrayList<>();
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                stacks.add(new ItemStack(holder));
            }
            return stacks;
        }
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(item.id())).map(found -> List.of(sample(found, item.sample())))
                .orElse(List.of());
    }

    private static ItemStack sample(Item item, String sample) {
        return switch (sample) {
            case "" -> new ItemStack(item);
            case "water" -> PotionContents.createItemStack(item, Potions.WATER);
            default -> {
                // A typical lot at this roast, whose batch picks the roasted or ground coffee's look
                ItemStack typical = item == ModItems.GROUND_COFFEE.get() ? ModCreativeTabs.groundSample()
                        : ModCreativeTabs.roastedSample(sample.equals("defective") ? RoastOutcome.DARK : RoastOutcome.valueOf(sample.toUpperCase(Locale.ROOT)));
                if (sample.equals("defective")) {
                    var batch = typical.get(ModDataComponents.BATCH.get());
                    typical.set(ModDataComponents.BATCH.get(), batch.withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4.5)));
                }
                yield typical;
            }
        };
    }
}
