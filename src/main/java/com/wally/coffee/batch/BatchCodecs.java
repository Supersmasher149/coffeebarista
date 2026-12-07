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
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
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

    // {dose: 15.0d, water: 250.0d, seconds: 207.0d}
    // A brew from a method with its own reference scale adds scale: 1.0d. Left out when it is the pour-over's own for
    // that dose and water (every brew so far), which is also what a brew saved without it loads as.
    private record BrewFields(double dose, double water, double seconds, Optional<Double> scale) {}

    public static final Codec<Brew> BREW = RecordCodecBuilder.<BrewFields>create(i -> i.group(
            Codec.DOUBLE.fieldOf("dose").forGetter(BrewFields::dose),
            Codec.DOUBLE.fieldOf("water").forGetter(BrewFields::water),
            Codec.DOUBLE.fieldOf("seconds").forGetter(BrewFields::seconds),
            addedLater("scale", Codec.DOUBLE).forGetter(BrewFields::scale)
    ).apply(i, BrewFields::new)).comapFlatMap(BatchCodecs::brew, b -> new BrewFields(b.dose(), b.water(), b.seconds(),
            b.scale() == PourOver.brewScale(b.dose(), b.water()) ? Optional.empty() : Optional.of(b.scale())));

    private static final StreamCodec<ByteBuf, Brew> BREW_STREAM = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Brew::dose,
            ByteBufCodecs.DOUBLE, Brew::water,
            ByteBufCodecs.DOUBLE, Brew::seconds,
            ByteBufCodecs.DOUBLE, Brew::scale,
            Brew::new);

    // {yield: 19.7d, strength: 1.18d, flavour: "balanced"}
    private record ExtractionFields(double yield, double strength, Flavour flavour) {}

    public static final Codec<Extraction> EXTRACTION = RecordCodecBuilder.<ExtractionFields>create(i -> i.group(
            Codec.doubleRange(0, 100).fieldOf("yield").forGetter(ExtractionFields::yield),
            Codec.doubleRange(0, 100).fieldOf("strength").forGetter(ExtractionFields::strength),
            PlantCodecs.enumCodec(Flavour.values(), Flavour::id).fieldOf("flavour").forGetter(ExtractionFields::flavour)
    ).apply(i, ExtractionFields::new)).comapFlatMap(BatchCodecs::extraction,
            e -> new ExtractionFields(e.yield(), e.strength(), e.flavour()));

    private static final StreamCodec<ByteBuf, Extraction> EXTRACTION_STREAM = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Extraction::yield,
            ByteBufCodecs.DOUBLE, Extraction::strength,
            ordinal(Flavour.values()), Extraction::flavour,
            Extraction::new);

    // {species: "arabica", source_grade: "fine", moisture: 11.5d, quality: 70.0d}
    // Quality may be left out (in commands or data packs): the batch then starts from its source grade.
    // Roasted coffee adds roast: {...}; batches saved before roasting existed have none and load as unroasted.
    // Ground coffee adds grind: {...}, brewed coffee brew: {...} and a measured cup extraction: {...} in the same way.
    // A grind without a roast, a brew without a grind, or an extraction without a brew, is refused as bad data, like a
    // roast whose defect doesn't match its outcome.
    private record BatchFields(Species species, FruitGrade sourceGrade, double moisture, Optional<Double> quality,
            Optional<Roast> roast, Optional<Grind> grind, Optional<Brew> brew, Optional<Extraction> extraction) {}

    public static final Codec<CoffeeBatch> BATCH = RecordCodecBuilder.<BatchFields>create(i -> i.group(
            PlantCodecs.SPECIES.fieldOf("species").forGetter(BatchFields::species),
            PlantCodecs.FRUIT_GRADE.fieldOf("source_grade").forGetter(BatchFields::sourceGrade),
            PERCENT.fieldOf("moisture").forGetter(BatchFields::moisture),
            addedLater("quality", PERCENT).forGetter(BatchFields::quality),
            addedLater("roast", ROAST).forGetter(BatchFields::roast),
            addedLater("grind", GRIND).forGetter(BatchFields::grind),
            addedLater("brew", BREW).forGetter(BatchFields::brew),
            addedLater("extraction", EXTRACTION).forGetter(BatchFields::extraction)
    ).apply(i, BatchFields::new)).comapFlatMap(BatchCodecs::restore, batch -> new BatchFields(batch.species(),
            batch.sourceGrade(), batch.moisture(), Optional.of(batch.quality()), batch.roast(), batch.grind(), batch.brew(),
            batch.extraction()));

    // Written out field by field: 1.21.1's StreamCodec.composite takes at most six fields (26.3's takes more), and the
    // bytes are the same as the composite's
    public static final StreamCodec<ByteBuf, CoffeeBatch> BATCH_STREAM = new StreamCodec<>() {
        private final StreamCodec<ByteBuf, Species> species = ordinal(Species.values());
        private final StreamCodec<ByteBuf, FruitGrade> grade = ordinal(FruitGrade.values());
        private final StreamCodec<ByteBuf, Optional<Roast>> roast = addedLater(ROAST_STREAM);
        private final StreamCodec<ByteBuf, Optional<Grind>> grind = addedLater(GRIND_STREAM);
        private final StreamCodec<ByteBuf, Optional<Brew>> brew = addedLater(BREW_STREAM);
        private final StreamCodec<ByteBuf, Optional<Extraction>> extraction = addedLater(EXTRACTION_STREAM);

        @Override
        public CoffeeBatch decode(ByteBuf buf) {
            return new CoffeeBatch(this.species.decode(buf), this.grade.decode(buf), ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf), this.roast.decode(buf), this.grind.decode(buf), this.brew.decode(buf),
                    this.extraction.decode(buf));
        }

        @Override
        public void encode(ByteBuf buf, CoffeeBatch batch) {
            this.species.encode(buf, batch.species());
            this.grade.encode(buf, batch.sourceGrade());
            ByteBufCodecs.DOUBLE.encode(buf, batch.moisture());
            ByteBufCodecs.DOUBLE.encode(buf, batch.quality());
            this.roast.encode(buf, batch.roast());
            this.grind.encode(buf, batch.grind());
            this.brew.encode(buf, batch.brew());
            this.extraction.encode(buf, batch.extraction());
        }
    };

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

    // A batch saved without a quality starts from its source grade
    private static DataResult<CoffeeBatch> restore(BatchFields fields) {
        try {
            return DataResult.success(new CoffeeBatch(fields.species(), fields.sourceGrade(), fields.moisture(),
                    fields.quality().orElseGet(() -> CoffeeBatch.startingQuality(fields.sourceGrade())), fields.roast(), fields.grind(),
                    fields.brew(), fields.extraction()));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    // Roast's constructor refuses a defect that doesn't match the outcome; report that as bad data rather than throw
    private static DataResult<Roast> roast(RoastFields fields) {
        try {
            return DataResult.success(new Roast(fields.outcome(), fields.defect(), fields.development()));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    // Brew's constructor refuses an empty dose, no water or no contact time; report that as bad data rather than throw
    private static DataResult<Brew> brew(BrewFields fields) {
        try {
            return DataResult.success(fields.scale()
                    .map(scale -> new Brew(fields.dose(), fields.water(), fields.seconds(), scale))
                    .orElseGet(() -> new Brew(fields.dose(), fields.water(), fields.seconds())));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    // Extraction's constructor refuses values out of range; report that as bad data rather than throw
    private static DataResult<Extraction> extraction(ExtractionFields fields) {
        try {
            return DataResult.success(new Extraction(fields.yield(), fields.strength(), fields.flavour()));
        } catch (IllegalArgumentException | NullPointerException e) {
            return DataResult.error(e::getMessage);
        }
    }

    private static <E extends Enum<E>> StreamCodec<ByteBuf, E> ordinal(E[] values) {
        IntFunction<E> byId = ByIdMap.continuous(Enum::ordinal, values, ByIdMap.OutOfBoundsStrategy.ZERO);
        return ByteBufCodecs.idMapper(byId, Enum::ordinal);
    }
}
