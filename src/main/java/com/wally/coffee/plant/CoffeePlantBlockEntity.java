package com.wally.coffee.plant;

import com.wally.coffee.plant.PlantCodecs;
import com.wally.coffee.registry.ModBlockEntities;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.wally.coffee.world.NbtInput;
import com.wally.coffee.world.NbtOutput;

// Holds one plant's genetics and condition. Only the block state is sent to clients.
public class CoffeePlantBlockEntity extends BlockEntity {
    private Genetics genetics;
    private PlantState plant = new PlantState();

    public CoffeePlantBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COFFEE_PLANT.get(), pos, state);
        this.genetics = Genetics.defaults(species(state));
        // Worldgen can place an already mature shrub before its block entity is created.
        this.plant.stage = state.getValue(CoffeePlantBlock.STAGE).growthStage();
    }

    private static Species species(BlockState state) {
        return ((CoffeePlantBlock) state.getBlock()).species();
    }

    public Genetics genetics() {
        return this.genetics;
    }

    public PlantState plant() {
        return this.plant;
    }

    // Genetics of the wrong species (only possible through commands) are ignored
    public void setGenetics(Genetics genetics) {
        if (genetics.species() == species(this.getBlockState())) {
            this.genetics = genetics;
            this.setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NbtOutput output = new NbtOutput(tag, registries);
        output.store("genetics", PlantCodecs.GENETICS, this.genetics);
        output.store("plant", PlantCodecs.PLANT_STATE, this.plant);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NbtInput input = new NbtInput(tag, registries);
        input.read("genetics", PlantCodecs.GENETICS).ifPresent(g -> this.genetics = g);
        this.plant = input.read("plant", PlantCodecs.PLANT_STATE).orElseGet(PlantState::new);
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        Genetics inherited = components.get(ModDataComponents.GENETICS.get());
        if (inherited != null) {
            this.setGenetics(inherited);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModDataComponents.GENETICS.get(), this.genetics);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("genetics");
    }
}
