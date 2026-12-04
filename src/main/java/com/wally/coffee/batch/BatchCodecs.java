package com.wally.coffee.batch;

import java.util.Optional;
import java.util.function.IntFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.plant.PlantCodecs;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingHistory;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

// Save and network formats of the coffee batch component.
// Fields added for later stages must be optional, so batches saved before them keep loading.
public final class BatchCodecs {
    private static final Codec<Double> PERCENT = Codec.doubleRange(CoffeeBatch.MIN_PERCENT, CoffeeBatch.MAX_PERCENT);

    // {outcome: "medium", development: 1.42d}, or {outcome: "defective", defect: "burnt", development: 4.3d}
    private record RoastFields(RoastOutcome outcome, RoastDefect defect, double development) {}

    public static final Codec<Roast> ROAST = RecordCodecBuilder.<RoastFields>create(i -> i.group(
            PlantCodecs.enumCodec(RoastOutcome.values(), RoastOutcome::id).fieldOf("outcome").forGetter(RoastFields::outcome),
            PlantCodecs.enumCodec(RoastDefect.values(), RoastDefect::id).optionalFieldOf("defect", RoastDefect.NONE).forGetter(RoastFields::defect),
            Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("development").forGetter(RoastFields::development)
    ).apply(i, RoastFields::new)).comapFlatMap(BatchCodecs::roast, r -> new RoastFields(r.outcome(), r.defect(), r.development()));

    private static final StreamCodec<ByteBuf, Roast> ROAST_STREAM = StreamCodec.composite(
            ordinal(RoastOutcome.values()), Roast::outcome,
            ordinal(RoastDefect.values()), Roast::defect,
            ByteBufCodecs.DOUBLE, Roast::development,
            Roast::new);

    // {size: "medium", consistency: 74.0d}
    public static final Codec<Grind> GRIND = RecordCodecBuilder.create(i -> i.group(
            PlantCodecs.enumCodec(GrindSize.values(), GrindSize::id).fieldOf("size").forGetter(Grind::size),
            Codec.doubleRange(Grind.MIN_CONSISTENCY, Grind.MAX_CONSISTENCY).fieldOf("consistency").forGetter(Grind::consistency)
    ).apply(i, Grind::new));

    private static final StreamCodec<ByteBuf, Grind> GRIND_STREAM = StreamCodec.composite(
            ordinal(GrindSize.values()), Grind::size,
            ByteBufCodecs.DOUBLE, Grind::consistency,
            Grind::new);

    // {species: "arabica", source_grade: "fine", moisture: 11.5d, quality: 70.0d}
    // Quality may be left out (in commands or data packs): the batch then starts from its source grade.
    // Roasted coffee adds roast: {...}; batches saved before roasting existed have none and load as unroasted.
    // Ground coffee adds grind: {...} in the same way.
    public static final Codec<CoffeeBatch> BATCH = RecordCodecBuilder.create(i -> i.group(
            PlantCodecs.SPECIES.fieldOf("species").forGetter(CoffeeBatch::species),
            PlantCodecs.FRUIT_GRADE.fieldOf("source_grade").forGetter(CoffeeBatch::sourceGrade),
            PERCENT.fieldOf("moisture").forGetter(CoffeeBatch::moisture),
            PERCENT.optionalFieldOf("quality").forGetter(batch -> Optional.of(batch.quality())),
            ROAST.optionalFieldOf("roast").forGetter(CoffeeBatch::roast),
            GRIND.optionalFieldOf("grind").forGetter(CoffeeBatch::grind)
    ).apply(i, BatchCodecs::restore));

    public static final StreamCodec<ByteBuf, CoffeeBatch> BATCH_STREAM = StreamCodec.composite(
            ordinal(Species.values()), CoffeeBatch::species,
            ordinal(FruitGrade.values()), CoffeeBatch::sourceGrade,
            ByteBufCodecs.DOUBLE, CoffeeBatch::moisture,
            ByteBufCodecs.DOUBLE, CoffeeBatch::quality,
            ByteBufCodecs.optional(ROAST_STREAM), CoffeeBatch::roast,
            ByteBufCodecs.optional(GRIND_STREAM), CoffeeBatch::grind,
            CoffeeBatch::new);

    public static final Codec<DryingHistory> DRYING = RecordCodecBuilder.create(i -> i.group(
            PERCENT.fieldOf("lowest_moisture").forGetter(DryingHistory::lowestMoisture),
            Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("spoilage").forGetter(DryingHistory::spoilage)
    ).apply(i, DryingHistory::new));

    private BatchCodecs() {}

    private static CoffeeBatch restore(Species species, FruitGrade sourceGrade, double moisture, Optional<Double> quality,
            Optional<Roast> roast, Optional<Grind> grind) {
        return new CoffeeBatch(species, sourceGrade, moisture, quality.orElseGet(() -> CoffeeBatch.startingQuality(sourceGrade)), roast,
                grind);
    }

    // Roast's constructor refuses a defect that doesn't match the outcome; report that as bad data rather than throw
    private static DataResult<Roast> roast(RoastFields fields) {
        try {
            return DataResult.success(new Roast(fields.outcome(), fields.defect(), fields.development()));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    private static <E extends Enum<E>> StreamCodec<ByteBuf, E> ordinal(E[] values) {
        IntFunction<E> byId = ByIdMap.continuous(Enum::ordinal, values, ByIdMap.OutOfBoundsStrategy.ZERO);
        return ByteBufCodecs.idMapper(byId, Enum::ordinal);
    }
}
