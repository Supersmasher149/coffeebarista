package com.wally.coffee.datagen;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.brew.PourOverBrewerBlock;
import com.wally.coffee.drying.DryingRackBlock;
import com.wally.coffee.grind.HandGrinderBlock;
import com.wally.coffee.plant.CoffeePlantBlock;
import com.wally.coffee.registry.ModBlocks;
import com.wally.coffee.roast.RoastingPanBlock;

import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

// Blockstates and block models for everything that is plain enough to generate: the plants (one cross model per stage
// and condition), the stations' blockstates and the roasting pan's bean layers. The hand-modelled shapes stay
// hand-written (see the Resources paragraph of CLAUDE.md): the drying rack, hand grinder, roasting pan and carafe
// brewer models, which this provider only points at.
public final class CoffeeBlockModels extends BlockStateProvider {
    public CoffeeBlockModels(PackOutput output, ExistingFileHelper files) {
        super(output, CoffeeBarista.MODID, files);
    }

    @Override
    protected void registerStatesAndModels() {
        this.plant(ModBlocks.ARABICA_PLANT.get());
        this.plant(ModBlocks.ROBUSTA_PLANT.get());
        this.dryingRack();
        this.roastingPan();
        this.handGrinder();
        this.brewer();
    }

    // A shrub is a cross of one texture per growth stage and condition: <species>_plant_<stage>_<condition>. 1.21.1
    // takes a block's render layer from its model, and the shrubs' textures have clear pixels, so they are cutout.
    private void plant(Block plant) {
        String name = plant.builtInRegistryHolder().key().location().getPath();
        this.getVariantBuilder(plant).forAllStates(state -> {
            String model = name + "_" + state.getValue(CoffeePlantBlock.STAGE).getSerializedName() + "_"
                    + state.getValue(CoffeePlantBlock.CONDITION).getSerializedName();
            ModelFile file = this.models().withExistingParent(model, mcLoc("block/cross"))
                    .texture("cross", modLoc("block/" + model))
                    .renderType(mcLoc("cutout"));
            return ConfiguredModel.builder().modelFile(file).build();
        });
    }

    // Drying rack: one model per contents. The models are hand-written and also serve as the item.
    private void dryingRack() {
        this.getVariantBuilder(ModBlocks.DRYING_RACK.get()).forAllStates(state ->
                ConfiguredModel.builder().modelFile(existing("drying_rack_" + state.getValue(DryingRackBlock.CONTENTS).getSerializedName())).build());
    }

    // Roasting pan: the empty pan and a layer of beans in a colour for each roast phase. The pan itself is
    // hand-written; each beans model only names its bean texture.
    private void roastingPan() {
        this.getVariantBuilder(ModBlocks.ROASTING_PAN.get()).forAllStates(state -> {
            RoastingPanBlock.Contents contents = state.getValue(RoastingPanBlock.CONTENTS);
            String model = "roasting_pan_" + contents.getSerializedName();
            if (contents != RoastingPanBlock.Contents.EMPTY) {
                this.models().withExistingParent(model, modLoc("block/roasting_pan_beans"))
                        .texture("beans", modLoc("block/roasting_pan_beans_" + contents.getSerializedName()));
            }
            return ConfiguredModel.builder().modelFile(existing(model)).build();
        });
    }

    // Hand grinder: the body turned to face the player, and the beans in the hopper when loaded
    private void handGrinder() {
        MultiPartBlockStateBuilder grinder = this.getMultipartBuilder(ModBlocks.HAND_GRINDER.get());
        ModelFile body = existing("hand_grinder");
        int y = 0;
        for (Direction facing : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            grinder.part().modelFile(body).rotationY(y).addModel().condition(HandGrinderBlock.FACING, facing);
            y += 90;
        }
        grinder.part().modelFile(existing("hand_grinder_beans")).addModel().condition(HandGrinderBlock.LOADED, true);
    }

    // Carafe brewer: the carafe, then the filter, grounds and coffee on top according to its stage and level. The
    // models are written by tools/models/brewer_models.py.
    private void brewer() {
        PourOverBrewerBlock.Stage filter = PourOverBrewerBlock.Stage.FILTER;
        PourOverBrewerBlock.Stage grounds = PourOverBrewerBlock.Stage.GROUNDS;
        PourOverBrewerBlock.Stage brewing = PourOverBrewerBlock.Stage.BREWING;
        PourOverBrewerBlock.Stage ready = PourOverBrewerBlock.Stage.READY;
        MultiPartBlockStateBuilder brewer = this.getMultipartBuilder(ModBlocks.POUR_OVER_BREWER.get());
        brewer.part().modelFile(existing("pour_over_brewer")).addModel().end();
        brewer.part().modelFile(existing("pour_over_brewer_filter")).addModel().condition(PourOverBrewerBlock.STAGE, filter, grounds, brewing, ready);
        brewer.part().modelFile(existing("pour_over_brewer_grounds")).addModel().condition(PourOverBrewerBlock.STAGE, grounds);
        brewer.part().modelFile(existing("pour_over_brewer_wet_grounds")).addModel().condition(PourOverBrewerBlock.STAGE, brewing, ready);
        for (int level = 0; level < PourOverBrewerBlock.LEVEL_FULL; level++) {
            MultiPartBlockStateBuilder.PartBuilder part = brewer.part().modelFile(existing("pour_over_brewer_coffee_brewing_" + level)).addModel();
            part.nestedGroup().condition(PourOverBrewerBlock.STAGE, brewing).end();
            part.nestedGroup().condition(PourOverBrewerBlock.LEVEL, level).end();
        }
        brewer.part().modelFile(existing("pour_over_brewer_coffee_ready")).addModel().condition(PourOverBrewerBlock.STAGE, ready);
    }

    private ModelFile existing(String blockModel) {
        return new ModelFile.UncheckedModelFile(modLoc("block/" + blockModel));
    }
}
