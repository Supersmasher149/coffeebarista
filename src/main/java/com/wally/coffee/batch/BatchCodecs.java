package com.wally.coffee.batch;

import java.util.Optional;
import java.util.function.IntFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.plant.PlantCodecs;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingHistory;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

// Save and network formats of the coffee batch component.
// Fields added for later stages must be optional, so batches saved before them keep loading.
public final class BatchCodecs {
    private static final Codec<Double> PERCENT = Codec.doubleRange(CoffeeBatch.MIN_PERCENT, CoffeeBatch.MAX_PERCENT);

    // {species: "arabica", source_grade: "fine", moisture: 11.5d, quality: 70.0d}
    // Quality may be left out (in commands or data packs): the batch then starts from its source grade.
    public static final Codec<CoffeeBatch> BATCH = RecordCodecBuilder.create(i -> i.group(
            PlantCodecs.SPECIES.fieldOf("species").forGetter(CoffeeBatch::species),
            PlantCodecs.FRUIT_GRADE.fieldOf("source_grade").forGetter(CoffeeBatch::sourceGrade),
            PERCENT.fieldOf("moisture").forGetter(CoffeeBatch::moisture),
            PERCENT.optionalFieldOf("quality").forGetter(batch -> Optional.of(batch.quality()))
    ).apply(i, BatchCodecs::restore));

    public static final StreamCodec<ByteBuf, CoffeeBatch> BATCH_STREAM = StreamCodec.composite(
            ordinal(Species.values()), CoffeeBatch::species,
            ordinal(FruitGrade.values()), CoffeeBatch::sourceGrade,
            ByteBufCodecs.DOUBLE, CoffeeBatch::moisture,
            ByteBufCodecs.DOUBLE, CoffeeBatch::quality,
            CoffeeBatch::new);

    public static final Codec<DryingHistory> DRYING = RecordCodecBuilder.create(i -> i.group(
            PERCENT.fieldOf("lowest_moisture").forGetter(DryingHistory::lowestMoisture),
            Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("spoilage").forGetter(DryingHistory::spoilage)
    ).apply(i, DryingHistory::new));

    private BatchCodecs() {}

    private static CoffeeBatch restore(Species species, FruitGrade sourceGrade, double moisture, Optional<Double> quality) {
        return new CoffeeBatch(species, sourceGrade, moisture, quality.orElseGet(() -> CoffeeBatch.startingQuality(sourceGrade)));
    }

    private static <E extends Enum<E>> StreamCodec<ByteBuf, E> ordinal(E[] values) {
        IntFunction<E> byId = ByIdMap.continuous(Enum::ordinal, values, ByIdMap.OutOfBoundsStrategy.ZERO);
        return ByteBufCodecs.idMapper(byId, Enum::ordinal);
    }
}
