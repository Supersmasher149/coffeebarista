package com.wally.coffee.registry;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.drink.BrewedCoffeeItem;
import com.wally.coffee.guide.GuideBookItem;
import com.wally.coffee.loupe.CoffeeLoupeItem;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CoffeeBarista.MODID);

    // Block items
    public static final DeferredItem<BlockItem> DRYING_RACK = ITEMS.registerSimpleBlockItem("drying_rack", ModBlocks.DRYING_RACK);
    public static final DeferredItem<BlockItem> ROASTING_PAN = ITEMS.registerSimpleBlockItem("roasting_pan", ModBlocks.ROASTING_PAN);
    public static final DeferredItem<BlockItem> HAND_GRINDER = ITEMS.registerSimpleBlockItem("hand_grinder", ModBlocks.HAND_GRINDER);
    public static final DeferredItem<BlockItem> POUR_OVER_BREWER = ITEMS.registerSimpleBlockItem("pour_over_brewer", ModBlocks.POUR_OVER_BREWER);

    // Coffee beans, which plant their shrub when used on soil
    public static final DeferredItem<BlockItem> ARABICA_BEANS = ITEMS.registerItem("arabica_beans",
            p -> new BlockItem(ModBlocks.ARABICA_PLANT.get(), p.useItemDescriptionPrefix()
                    .component(ModDataComponents.GENETICS, Genetics.defaults(Species.ARABICA))));
    public static final DeferredItem<BlockItem> ROBUSTA_BEANS = ITEMS.registerItem("robusta_beans",
            p -> new BlockItem(ModBlocks.ROBUSTA_PLANT.get(), p.useItemDescriptionPrefix()
                    .component(ModDataComponents.GENETICS, Genetics.defaults(Species.ROBUSTA))));

    // Harvested fruit, carrying its genetics and grade as data components
    public static final DeferredItem<Item> ARABICA_CHERRIES = ITEMS.registerSimpleItem("arabica_cherries");
    public static final DeferredItem<Item> ROBUSTA_CHERRIES = ITEMS.registerSimpleItem("robusta_cherries");

    // Cherries off the drying rack, carrying a coffee batch and drying history. Hulled by hand into green coffee.
    public static final DeferredItem<Item> DRIED_CHERRIES = ITEMS.registerSimpleItem("dried_cherries");

    // Hulled coffee for roasting. Its species, grade and moisture travel in its coffee batch component; it cannot be planted.
    public static final DeferredItem<Item> GREEN_COFFEE = ITEMS.registerSimpleItem("green_coffee");

    // Beans off the roasting pan. The roast travels in the coffee batch component, which also picks the item's look.
    public static final DeferredItem<Item> ROASTED_COFFEE = ITEMS.registerSimpleItem("roasted_coffee");

    // Roasted coffee through the hand grinder. The grind joins the roast in the coffee batch component, ready for brewing.
    public static final DeferredItem<Item> GROUND_COFFEE = ITEMS.registerSimpleItem("ground_coffee");

    // An empty cup, filled at a brewer
    public static final DeferredItem<Item> COFFEE_CUP = ITEMS.registerSimpleItem("coffee_cup", p -> p.stacksTo(16));

    // A cup of coffee from a brewer. The brew joins the roast and grind in the coffee batch component. Drinking it gives
    // effects from the batch's extraction and quality, and the empty cup back.
    public static final DeferredItem<BrewedCoffeeItem> BREWED_COFFEE = ITEMS.registerItem("brewed_coffee", BrewedCoffeeItem::new,
            p -> p.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible().build(), Consumables.DEFAULT_DRINK)
                    .usingConvertsTo(COFFEE_CUP.get()).stacksTo(16));

    // The guide, which opens its own screen (client/guide)
    public static final DeferredItem<GuideBookItem> GUIDE_BOOK = ITEMS.registerItem("guide_book", GuideBookItem::new, p -> p.stacksTo(1));

    public static final DeferredItem<CoffeeLoupeItem> COFFEE_LOUPE = ITEMS.registerItem("coffee_loupe", CoffeeLoupeItem::new, p -> p.stacksTo(1));

    private ModItems() {}

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
