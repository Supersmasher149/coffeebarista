package com.wally.coffee;

import com.wally.coffee.client.ClientConfig;
import com.wally.coffee.client.RoastLevelProperty;
import com.wally.coffee.client.guide.GuideScreen;
import com.wally.coffee.guide.GuideBookItem;
import com.wally.coffee.batch.CoffeeText;
import com.wally.coffee.batch.CoffeeTooltip;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = CoffeeBarista.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = CoffeeBarista.MODID, value = Dist.CLIENT)
public class CoffeeBaristaClient {
    public CoffeeBaristaClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // Personal display options (full tooltips), next to the per-world gameplay rules
        container.registerConfig(ClientConfig.TYPE, ClientConfig.SPEC);
        // The guide book item opens its screen through this, so common code never names a client class
        GuideBookItem.openWith(GuideScreen::open);
    }

    @SubscribeEvent
    static void onItemTooltip(ItemTooltipEvent event) {
        Genetics genetics = event.getItemStack().get(ModDataComponents.GENETICS.get());
        FruitGrade grade = event.getItemStack().get(ModDataComponents.FRUIT_QUALITY.get());
        CoffeeBatch batch = event.getItemStack().get(ModDataComponents.BATCH.get());
        if (batch != null) {
            boolean driedCherries = event.getItemStack().is(ModItems.DRIED_CHERRIES.get());
            event.getToolTip().addAll(CoffeeTooltip.lines(batch, driedCherries,
                    ClientConfig.showDetails(Minecraft.getInstance().hasShiftDown())));
        } else if (grade != null) {
            event.getToolTip().add(CoffeeText.grade(grade));
        }
        if (genetics != null) {
            event.getToolTip().addAll(CoffeeText.genetics(genetics));
        }
    }

    // Lets item models pick a look by roast level; see assets/coffeebarista/items/roasted_coffee.json
    @SubscribeEvent
    static void onRegisterSelectProperties(RegisterSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, "roast_level"), RoastLevelProperty.TYPE);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        CoffeeBarista.LOGGER.info("HELLO FROM CLIENT SETUP");
        CoffeeBarista.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }
}
