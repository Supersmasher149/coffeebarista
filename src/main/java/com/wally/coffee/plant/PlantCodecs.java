package com.wally.coffee.plant;

import java.util.Optional;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthStage;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.util.ExtraCodecs;

public final class PlantCodecs {
    private static final Codec<Species> SPECIES = enumCodec(Species.values(), Species::id);
    private static final Codec<GrowthStage> STAGE = enumCodec(GrowthStage.values(), GrowthStage::id);
    private static final Codec<Integer> TRAIT = Codec.intRange(Genetics.MIN_TRAIT, Genetics.MAX_TRAIT);

    public static final Codec<FruitGrade> FRUIT_GRADE = enumCodec(FruitGrade.values(), FruitGrade::id);

    public static final Codec<Genetics> GENETICS = RecordCodecBuilder.create(i -> i.group(
            SPECIES.fieldOf("species").forGetter(Genetics::species),
            TRAIT.fieldOf("vigor").forGetter(Genetics::vigor),
            TRAIT.fieldOf("yield").forGetter(Genetics::yield),
            TRAIT.fieldOf("quality").forGetter(Genetics::quality),
            TRAIT.fieldOf("drought_tolerance").forGetter(Genetics::droughtTolerance),
            TRAIT.fieldOf("temperature_tolerance").forGetter(Genetics::temperatureTolerance),
            TRAIT.fieldOf("disease_resistance").forGetter(Genetics::diseaseResistance),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("generation").forGetter(Genetics::generation)
    ).apply(i, Genetics::new));

    public static final Codec<PlantState> PLANT_STATE = RecordCodecBuilder.create(i -> i.group(
            STAGE.fieldOf("stage").forGetter(s -> s.stage),
            Codec.DOUBLE.fieldOf("progress").forGetter(s -> s.progress),
            Codec.DOUBLE.fieldOf("hydration").forGetter(s -> s.hydration),
            Codec.DOUBLE.fieldOf("nutrients").forGetter(s -> s.nutrients),
            Codec.DOUBLE.fieldOf("stress").forGetter(s -> s.stress),
            Codec.DOUBLE.fieldOf("health").forGetter(s -> s.health),
            Codec.BOOL.fieldOf("diseased").forGetter(s -> s.diseased),
            Codec.DOUBLE.fieldOf("pollination").forGetter(s -> s.pollination),
            GENETICS.optionalFieldOf("pollen").forGetter(s -> s.pollen),
            Codec.DOUBLE.fieldOf("quality_sum").forGetter(s -> s.qualitySum),
            Codec.DOUBLE.fieldOf("fit_sum").forGetter(s -> s.fitSum),
            Codec.INT.fieldOf("samples").forGetter(s -> s.samples)
    ).apply(i, PlantCodecs::restorePlant));

    private PlantCodecs() {}

    // Match the strings and compressed ordinals used by the original Minecraft enum codecs.
    private static <E extends Enum<E>> Codec<E> enumCodec(E[] values, Function<E, String> id) {
        Codec<E> named = Codec.stringResolver(id, name -> {
            for (E value : values) {
                if (id.apply(value).equals(name)) {
                    return value;
                }
            }
            return null;
        });
        Codec<E> compressed = ExtraCodecs.idResolverCodec(
                Enum::ordinal, index -> index >= 0 && index < values.length ? values[index] : null, -1);
        return ExtraCodecs.orCompressed(named, compressed);
    }

    private static PlantState restorePlant(GrowthStage stage, double progress, double hydration, double nutrients, double stress,
            double health, boolean diseased, double pollination, Optional<Genetics> pollen, double qualitySum, double fitSum, int samples) {
        PlantState plant = new PlantState();
        plant.stage = stage;
        plant.progress = progress;
        plant.hydration = hydration;
        plant.nutrients = nutrients;
        plant.stress = stress;
        plant.health = health;
        plant.diseased = diseased;
        plant.pollination = pollination;
        plant.pollen = pollen;
        plant.qualitySum = qualitySum;
        plant.fitSum = fitSum;
        plant.samples = samples;
        return plant;
    }
}
