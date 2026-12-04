package com.wally.coffee.batch;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.IntFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.plant.PlantCodecs;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingHistory;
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

    // {species: "arabica", source_grade: "fine", moisture: 11.5d, quality: 70.0d}
    // Quality may be left out (in commands or data packs): the batch then starts from its source grade.
    // Roasted coffee adds roast: {...}; batches saved before roasting existed have none and load as unroasted.
    public static final Codec<CoffeeBatch> BATCH = RecordCodecBuilder.create(i -> i.group(
            PlantCodecs.SPECIES.fieldOf("species").forGetter(CoffeeBatch::species),
            PlantCodecs.FRUIT_GRADE.fieldOf("source_grade").forGetter(CoffeeBatch::sourceGrade),
            PERCENT.fieldOf("moisture").forGetter(CoffeeBatch::moisture),
            addedLater("quality", PERCENT).forGetter(batch -> Optional.of(batch.quality())),
            addedLater("roast", ROAST).forGetter(CoffeeBatch::roast)
    ).apply(i, BatchCodecs::restore));

    public static final StreamCodec<ByteBuf, CoffeeBatch> BATCH_STREAM = StreamCodec.composite(
            ordinal(Species.values()), CoffeeBatch::species,
            ordinal(FruitGrade.values()), CoffeeBatch::sourceGrade,
            ByteBufCodecs.DOUBLE, CoffeeBatch::moisture,
            ByteBufCodecs.DOUBLE, CoffeeBatch::quality,
            addedLater(ROAST_STREAM), CoffeeBatch::roast,
            CoffeeBatch::new);

    // {lowest_moisture: 10.4d, spoilage: 1.2d, start_quality: 70.0d}
    // Dried cherries saved before start_quality existed have none and are judged from their source grade.
    public static final Codec<DryingHistory> DRYING = RecordCodecBuilder.create(i -> i.group(
            PERCENT.fieldOf("lowest_moisture").forGetter(DryingHistory::lowestMoisture),
            Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("spoilage").forGetter(DryingHistory::spoilage),
            addedLater("start_quality", PERCENT).forGetter(h -> boxed(h.startQuality()))
    ).apply(i, (lowest, spoilage, start) -> new DryingHistory(lowest, spoilage,
            start.map(OptionalDouble::of).orElse(OptionalDouble.empty()))));

    private BatchCodecs() {}

    /**
     * A field added in a later version of a save format. Data saved without it decodes to an empty Optional, and the
     * restoring code supplies the fallback. Every field added after the first version must go through this helper,
     * never a plain required field, so older saves keep loading.
     */
    public static <A> MapCodec<Optional<A>> addedLater(String name, Codec<A> codec) {
        return codec.optionalFieldOf(name);
    }

    /** The network form of {@link #addedLater(String, Codec)}: a presence flag, then the value if present. */
    public static <A> StreamCodec<ByteBuf, Optional<A>> addedLater(StreamCodec<ByteBuf, A> codec) {
        return ByteBufCodecs.optional(codec);
    }

    private static Optional<Double> boxed(OptionalDouble value) {
        return value.isPresent() ? Optional.of(value.getAsDouble()) : Optional.empty();
    }

    private static CoffeeBatch restore(Species species, FruitGrade sourceGrade, double moisture, Optional<Double> quality,
            Optional<Roast> roast) {
        return new CoffeeBatch(species, sourceGrade, moisture, quality.orElseGet(() -> CoffeeBatch.startingQuality(sourceGrade)), roast);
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
