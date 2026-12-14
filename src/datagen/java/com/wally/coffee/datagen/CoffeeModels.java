package com.wally.coffee.datagen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.client.RoastLevelProperty;
import com.wally.coffee.drying.DryingRackBlock;
import com.wally.coffee.grind.HandGrinderBlock;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.roast.RoastingPanBlock;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

// Blockstates, block and item models and item model definitions for everything that is plain enough to generate: the
// plants (one cross model per stage and condition), the stations' blockstates, the roasting pan's bean layers and
// every flat item. The hand-modelled shapes stay hand-written (see the Resources paragraph of CLAUDE.md): the drying
// rack, hand grinder, roasting pan and carafe brewer models, which this provider only points at.
public final class CoffeeModels extends ModelProvider {
    // The roast outcomes the roasted and ground coffee icons are chosen by (RoastLevelProperty), light to defective
    private static final String[] ROASTS = {"light", "medium", "dark", "defective"};

    public CoffeeModels(PackOutput output) {
        super(output, CoffeeBarista.MODID);
    }

    @Override
    protected void registerModels(BlockModelGenerators blocks, ItemModelGenerators items) {
        plant(blocks, ModBlocks.ARABICA_PLANT.get());
        plant(blocks, ModBlocks.ROBUSTA_PLANT.get());
        this.dryingRack(blocks, items);
        this.roastingPan(blocks, items);
        this.handGrinder(blocks, items);
        this.brewer(blocks, items);

        for (Item item : new Item[] {ModItems.ARABICA_BEANS.get(), ModItems.ROBUSTA_BEANS.get(), ModItems.ARABICA_CHERRIES.get(),
                ModItems.ROBUSTA_CHERRIES.get(), ModItems.DRIED_CHERRIES.get(), ModItems.GREEN_COFFEE.get(), ModItems.COFFEE_CUP.get(),
                ModItems.BREWED_COFFEE.get(), ModItems.COFFEE_LOUPE.get(), ModItems.GUIDE_BOOK.get()}) {
            items.generateFlatItem(item, ModelTemplates.FLAT_ITEM);
        }
        this.roastedItem(items, ModItems.ROASTED_COFFEE.get(), "roasted_coffee");
        this.roastedItem(items, ModItems.GROUND_COFFEE.get(), "ground_coffee");
    }

    // A shrub is a cross of one texture per growth stage and condition: <species>_plant_<stage>_<condition>
    private static void plant(BlockModelGenerators blocks, Block plant) {
        String name = plant.builtInRegistryHolder().key().identifier().getPath();
        PropertyDispatch<MultiVariant> variants = PropertyDispatch.initial(CoffeePlantBlock.CONDITION, CoffeePlantBlock.STAGE)
                .generate((condition, stage) -> {
                    String model = name + "_" + stage.getSerializedName() + "_" + condition.getSerializedName();
                    Identifier id = ModelTemplates.CROSS.create(blockId(model), TextureMapping.cross(new Material(blockId(model))), blocks.modelOutput);
                    return BlockModelGenerators.variant(BlockModelGenerators.plainModel(id));
                });
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(plant).with(variants));
    }

    // Drying rack: one model per contents. The models are hand-written and also serve as the item.
    private void dryingRack(BlockModelGenerators blocks, ItemModelGenerators items) {
        Block rack = ModBlocks.DRYING_RACK.get();
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(rack).with(PropertyDispatch.initial(DryingRackBlock.CONTENTS)
                .generate(contents -> existing("drying_rack_" + contents.getSerializedName()))));
        items.itemModelOutput.accept(ModItems.DRYING_RACK.get(), plainBlockModel("drying_rack_empty"));
    }

    // Roasting pan: the empty pan and a layer of beans in a colour for each roast phase. The pan itself is
    // hand-written; each beans model only names its bean texture.
    private void roastingPan(BlockModelGenerators blocks, ItemModelGenerators items) {
        ModelTemplate beans = new ModelTemplate(Optional.of(blockId("roasting_pan_beans")), Optional.empty(), BEANS);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(ModBlocks.ROASTING_PAN.get()).with(PropertyDispatch.initial(RoastingPanBlock.CONTENTS)
                .generate(contents -> {
                    String model = "roasting_pan_" + contents.getSerializedName();
                    if (contents != RoastingPanBlock.Contents.EMPTY) {
                        beans.create(blockId(model), new TextureMapping().put(BEANS, new Material(blockId("roasting_pan_beans_" + contents.getSerializedName()))), blocks.modelOutput);
                    }
                    return existing(model);
                })));
        items.itemModelOutput.accept(ModItems.ROASTING_PAN.get(), plainBlockModel("roasting_pan_empty"));
    }

    // Hand grinder: the body turned to face the player, and the beans in the hopper when loaded
    private void handGrinder(BlockModelGenerators blocks, ItemModelGenerators items) {
        MultiVariant body = existing("hand_grinder");
        blocks.blockStateOutput.accept(MultiPartGenerator.multiPart(ModBlocks.HAND_GRINDER.get())
                .with(new ConditionBuilder().term(HandGrinderBlock.FACING, Direction.NORTH), body)
                .with(new ConditionBuilder().term(HandGrinderBlock.FACING, Direction.EAST), body.with(BlockModelGenerators.Y_ROT_90))
                .with(new ConditionBuilder().term(HandGrinderBlock.FACING, Direction.SOUTH), body.with(BlockModelGenerators.Y_ROT_180))
                .with(new ConditionBuilder().term(HandGrinderBlock.FACING, Direction.WEST), body.with(BlockModelGenerators.Y_ROT_270))
                .with(new ConditionBuilder().term(HandGrinderBlock.LOADED, true), existing("hand_grinder_beans")));
        items.itemModelOutput.accept(ModItems.HAND_GRINDER.get(), plainBlockModel("hand_grinder"));
    }

    // Carafe brewer: the carafe, then the filter, grounds and coffee on top according to its stage and level. The
    // models are written by tools/models/brewer_models.py.
    private void brewer(BlockModelGenerators blocks, ItemModelGenerators items) {
        PourOverBrewerBlock.Stage filter = PourOverBrewerBlock.Stage.FILTER;
        PourOverBrewerBlock.Stage grounds = PourOverBrewerBlock.Stage.GROUNDS;
        PourOverBrewerBlock.Stage brewing = PourOverBrewerBlock.Stage.BREWING;
        PourOverBrewerBlock.Stage ready = PourOverBrewerBlock.Stage.READY;
        MultiPartGenerator brewer = MultiPartGenerator.multiPart(ModBlocks.POUR_OVER_BREWER.get())
                .with(existing("pour_over_brewer"))
                .with(new ConditionBuilder().term(PourOverBrewerBlock.STAGE, filter, grounds, brewing, ready), existing("pour_over_brewer_filter"))
                .with(new ConditionBuilder().term(PourOverBrewerBlock.STAGE, grounds), existing("pour_over_brewer_grounds"))
                .with(new ConditionBuilder().term(PourOverBrewerBlock.STAGE, brewing, ready), existing("pour_over_brewer_wet_grounds"));
        for (int level = 0; level < PourOverBrewerBlock.LEVEL_FULL; level++) {
            brewer = brewer.with(new ConditionBuilder().term(PourOverBrewerBlock.STAGE, brewing).term(PourOverBrewerBlock.LEVEL, level),
                    existing("pour_over_brewer_coffee_brewing_" + level));
        }
        brewer = brewer.with(new ConditionBuilder().term(PourOverBrewerBlock.STAGE, ready), existing("pour_over_brewer_coffee_ready"));
        blocks.blockStateOutput.accept(brewer);
        items.itemModelOutput.accept(ModItems.POUR_OVER_BREWER.get(), plainBlockModel("pour_over_brewer_item"));
    }

    // The icon follows the roast of the stack's batch (the client-only roast_level property); medium when it has none
    private void roastedItem(ItemModelGenerators items, Item item, String name) {
        List<SelectItemModel.SwitchCase<String>> cases = new ArrayList<>();
        for (String roast : ROASTS) {
            Identifier model = ModelTemplates.FLAT_ITEM.create(itemId(name + "_" + roast),
                    TextureMapping.layer0(new Material(itemId(name + "_" + roast))), items.modelOutput);
            cases.add(ItemModelUtils.when(roast, ItemModelUtils.plainModel(model)));
        }
        ItemModel.Unbaked fallback = ItemModelUtils.plainModel(itemId(name + "_medium"));
        items.itemModelOutput.accept(item, ItemModelUtils.select(new RoastLevelProperty(), fallback, cases));
    }

    private static final TextureSlot BEANS = TextureSlot.create("beans");

    private static MultiVariant existing(String blockModel) {
        return BlockModelGenerators.variant(BlockModelGenerators.plainModel(blockId(blockModel)));
    }

    private static ItemModel.Unbaked plainBlockModel(String blockModel) {
        return ItemModelUtils.plainModel(blockId(blockModel));
    }

    private static Identifier blockId(String path) {
        return Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, "block/" + path);
    }

    private static Identifier itemId(String path) {
        return Identifier.fromNamespaceAndPath(CoffeeBarista.MODID, "item/" + path);
    }
}
