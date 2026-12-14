package com.wally.coffee.datagen;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.client.RoastLevelProperty;
import com.wally.coffee.registry.ModItems;

import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

// Item models: every flat item, the roast icons the roasted and ground coffee choose from by roast level, and the block
// items, which only parent their block's model. (1.21.1 has no item model definitions: the roast icon is an override.)
public final class CoffeeItemModels extends ItemModelProvider {
    // The roast outcomes the roasted and ground coffee icons are chosen by (RoastLevelProperty), light to defective;
    // their position is the roast_level value
    private static final String[] ROASTS = {"light", "medium", "dark", "defective"};

    public CoffeeItemModels(PackOutput output, ExistingFileHelper files) {
        super(output, CoffeeBarista.MODID, files);
    }

    @Override
    protected void registerModels() {
        for (Item item : new Item[] {ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get(), ModItems.ARABICA_CHERRIES.get(),
                ModItems.ROBUSTA_CHERRIES.get(), ModItems.DRIED_CHERRIES.get(), ModItems.GREEN_COFFEE.get(), ModItems.COFFEE_CUP.get(),
                ModItems.BREWED_COFFEE.get(), ModItems.COFFEE_LOUPE.get(),
                ModItems.GUIDE_BOOK.get()}) {
            this.flat(item.builtInRegistryHolder().key().location().getPath());
        }
        this.roastedItem("roasted_coffee");
        this.roastedItem("ground_coffee");

        // Block items: the block's own model
        this.blockItem("drying_rack", "drying_rack_empty");
        this.blockItem("roasting_pan", "roasting_pan_empty");
        this.blockItem("hand_grinder", "hand_grinder");
        this.blockItem("pour_over_brewer", "pour_over_brewer_item");
    }

    private ItemModelBuilder flat(String name) {
        return this.withExistingParent(name, mcLoc("item/generated")).texture("layer0", modLoc("item/" + name));
    }

    private void blockItem(String item, String blockModel) {
        this.withExistingParent(item, modLoc("block/" + blockModel));
    }

    // The icon follows the roast of the stack's batch (the client-only roast_level property); medium when it has none
    private void roastedItem(String name) {
        ItemModelBuilder[] icons = new ItemModelBuilder[ROASTS.length];
        for (int i = 0; i < ROASTS.length; i++) {
            icons[i] = this.flat(name + "_" + ROASTS[i]);
        }
        ItemModelBuilder parent = this.withExistingParent(name, modLoc("item/" + name + "_medium"));
        for (int i = 0; i < ROASTS.length; i++) {
            parent.override().predicate(RoastLevelProperty.ID, i + 1).model(icons[i]).end();
        }
    }
}
