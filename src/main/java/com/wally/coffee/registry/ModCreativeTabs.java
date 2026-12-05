package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastSimulator;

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
                output.accept(roastedSample(RoastOutcome.LIGHT));
                output.accept(roastedSample(RoastOutcome.MEDIUM));
                output.accept(roastedSample(RoastOutcome.DARK));
                output.accept(ModItems.HAND_GRINDER.get());
                output.accept(groundSample());
                output.accept(ModItems.POUR_OVER_BREWER.get());
                output.accept(ModItems.COFFEE_CUP.get());
                output.accept(brewedSample());
            }).build());

    private ModCreativeTabs() {}

    // Processed coffee only exists as part of a batch, and the stations refuse it without one, so every processed item in
    // the tab carries a typical batch: dried, standard grade, and for later stages roasted, ground or brewed from that.
    private static ItemStack sample(Item item, Species species) {
        return withBatch(item, green(species));
    }

    /** Arabica roasted to the middle of the given outcome's development range, as it comes off the pan. */
    public static ItemStack roastedSample(RoastOutcome outcome) {
        return withBatch(ModItems.ROASTED_COFFEE.get(), roasted(outcome));
    }

    /** Medium-roast Arabica ground at medium, the pour-over size. */
    public static ItemStack groundSample() {
        return withBatch(ModItems.GROUND_COFFEE.get(), ground());
    }

    /** A cup of the ordinary pour-over: one dose of {@link #groundSample} and one pour. */
    public static ItemStack brewedSample() {
        return withBatch(ModItems.BREWED_COFFEE.get(), PourOver.brew(ground(), 1, 1));
    }

    private static CoffeeBatch green(Species species) {
        return CoffeeBatch.fromCherries(species, FruitGrade.STANDARD).withMoisture(11);
    }

    private static CoffeeBatch roasted(RoastOutcome outcome) {
        double development = switch (outcome) {
            case LIGHT -> (RoastSimulator.LIGHT_DEVELOPMENT + RoastSimulator.MEDIUM_DEVELOPMENT) / 2;
            case MEDIUM -> (RoastSimulator.MEDIUM_DEVELOPMENT + RoastSimulator.DARK_DEVELOPMENT) / 2;
            case DARK -> (RoastSimulator.DARK_DEVELOPMENT + RoastSimulator.BURNT_DEVELOPMENT) / 2;
            case DEFECTIVE -> throw new IllegalArgumentException("the tab offers no defective roast");
        };
        return green(Species.ARABICA).withMoisture(RoastSimulator.DRY_MOISTURE)
                .withRoast(new Roast(outcome, RoastDefect.NONE, development));
    }

    private static CoffeeBatch ground() {
        return HandGrinder.grind(roasted(RoastOutcome.MEDIUM), GrindSize.MEDIUM);
    }

    private static ItemStack withBatch(Item item, CoffeeBatch batch) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.BATCH.get(), batch);
        return stack;
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
