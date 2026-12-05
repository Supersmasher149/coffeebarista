package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CoffeeBarista.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.coffeebarista"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ModItems.EXAMPLE_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.EXAMPLE_ITEM.get());
                output.accept(ModItems.ARABICA_BEANS.get());
                output.accept(ModItems.ROBUSTA_BEANS.get());
                output.accept(ModItems.ARABICA_CHERRIES.get());
                output.accept(ModItems.ROBUSTA_CHERRIES.get());
                output.accept(ModItems.DRYING_RACK.get());
                output.accept(ModItems.ROASTING_PAN.get());
                output.accept(ModItems.HAND_GRINDER.get());
                output.accept(ModItems.POUR_OVER_BREWER.get());
                output.accept(ModItems.COFFEE_CUP.get());
                for (Species species : Species.values()) {
                    output.accept(sample(ModItems.DRIED_CHERRIES.get(), species));
                    output.accept(sample(ModItems.GREEN_COFFEE.get(), species));
                }
                output.accept(ModItems.COFFEE_LOUPE.get());
            }).build());

    private ModCreativeTabs() {}

    // Processed coffee only exists as part of a batch; the tab offers a typical dried, standard-grade one per species
    private static ItemStack sample(Item item, Species species) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.BATCH.get(), CoffeeBatch.fromCherries(species, FruitGrade.STANDARD).withMoisture(11));
        return stack;
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
        modEventBus.addListener(ModCreativeTabs::addToVanillaTabs);
    }

    // Adds mod entries to tabs that this mod doesn't own
    private static void addToVanillaTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ModItems.EXAMPLE_BLOCK_ITEM);
        }
    }
}
