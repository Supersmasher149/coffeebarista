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
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CoffeeBarista.MODID);

    // All mod items, in the order a player meets them: inspect and plant, harvest, dry, hull, roast, grind, brew, serve
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> COFFEEBARISTA_TAB = CREATIVE_MODE_TABS.register("coffeebarista", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.coffeebarista"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ModItems.ARABICA_BEANS.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.COFFEE_LOUPE.get());
                output.accept(ModItems.ARABICA_BEANS.get());
                output.accept(ModItems.ROBUSTA_BEANS.get());
                output.accept(ModItems.ARABICA_CHERRIES.get());
                output.accept(ModItems.ROBUSTA_CHERRIES.get());
                output.accept(ModItems.DRYING_RACK.get());
                output.accept(sample(ModItems.DRIED_CHERRIES.get(), Species.ARABICA));
                output.accept(sample(ModItems.DRIED_CHERRIES.get(), Species.ROBUSTA));
                output.accept(sample(ModItems.GREEN_COFFEE.get(), Species.ARABICA));
                output.accept(sample(ModItems.GREEN_COFFEE.get(), Species.ROBUSTA));
                output.accept(ModItems.ROASTING_PAN.get());
                output.accept(ModItems.ROASTED_COFFEE.get());
                output.accept(ModItems.HAND_GRINDER.get());
                output.accept(ModItems.GROUND_COFFEE.get());
                output.accept(ModItems.POUR_OVER_BREWER.get());
                output.accept(ModItems.COFFEE_CUP.get());
                output.accept(ModItems.BREWED_COFFEE.get());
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
    }
}
