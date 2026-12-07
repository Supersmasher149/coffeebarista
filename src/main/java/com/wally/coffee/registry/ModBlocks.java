package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.drying.DryingRackBlock;
import com.wally.coffee.grind.HandGrinderBlock;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.roast.RoastingPanBlock;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CoffeeBarista.MODID);

    // Coffee plants. These have no block item of their own: they are planted with their beans.
    public static final DeferredBlock<CoffeePlantBlock> ARABICA_PLANT = BLOCKS.registerBlock("arabica_plant",
            p -> new CoffeePlantBlock(p, Species.ARABICA, () -> ModItems.ARABICA_BEANS.get(), () -> ModItems.ARABICA_CHERRIES.get()),
            plantProperties());
    public static final DeferredBlock<CoffeePlantBlock> ROBUSTA_PLANT = BLOCKS.registerBlock("robusta_plant",
            p -> new CoffeePlantBlock(p, Species.ROBUSTA, () -> ModItems.ROBUSTA_BEANS.get(), () -> ModItems.ROBUSTA_CHERRIES.get()),
            plantProperties());

    public static final DeferredBlock<DryingRackBlock> DRYING_RACK = BLOCKS.registerBlock("drying_rack", DryingRackBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());

    public static final DeferredBlock<RoastingPanBlock> ROASTING_PAN = BLOCKS.registerBlock("roasting_pan", RoastingPanBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F).requiresCorrectToolForDrops().sound(SoundType.LANTERN).noOcclusion());

    public static final DeferredBlock<HandGrinderBlock> HAND_GRINDER = BLOCKS.registerBlock("hand_grinder", HandGrinderBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());

    public static final DeferredBlock<PourOverBrewerBlock> POUR_OVER_BREWER = BLOCKS.registerBlock("pour_over_brewer", PourOverBrewerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(1.0F).sound(SoundType.GLASS).noOcclusion());

    private ModBlocks() {}

    private static BlockBehaviour.Properties plantProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                .noCollission()
                .randomTicks()
                .instabreak()
                .sound(SoundType.SWEET_BERRY_BUSH)
                .pushReaction(PushReaction.DESTROY);
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
