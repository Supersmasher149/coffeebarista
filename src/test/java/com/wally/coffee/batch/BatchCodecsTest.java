package com.wally.coffee.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingHistory;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.drying.DryingState;
import com.wally.coffee.sim.drying.DryingStatus;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastBatches;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastInput;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastPhase;
import com.wally.coffee.sim.roast.RoastSimulator;
import com.wally.coffee.sim.roast.RoastState;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;

// Saved coffee batches and drying histories in every shape they have been written in, from the first version
// (no quality) through roasting (roast), grinding (grind), brewing (brew) and drying (start_quality). Fixtures live in src/test/resources/fixtures/batch.
class BatchCodecsTest {
    // ---- Old saves still load -------------------------------------------------------------------------------------

    @Test
    void batchSavedBeforeQualityStartsFromItsSourceGrade() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_before_quality.snbt");
        assertEquals(new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 11.5, CoffeeBatch.startingQuality(FruitGrade.FINE)), batch);
        assertFalse(batch.roast().isPresent());
    }

    @Test
    void batchSavedBeforeRoastingLoadsAsUnroasted() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_before_roast.snbt");
        assertEquals(new CoffeeBatch(Species.ROBUSTA, FruitGrade.STANDARD, 11.5, 40.25), batch);
        assertFalse(batch.roast().isPresent());
    }

    @Test
    void roastedBatchLoadsWithItsDefect() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_roasted_burnt.snbt");
        assertEquals(new CoffeeBatch(Species.ARABICA, FruitGrade.SPECIALTY, 1.5, 83.5)
                .withRoast(new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4.3)), batch);
        assertFalse(batch.grind().isPresent(), "coffee saved before grinding existed loads as whole beans");
    }

    @Test
    void groundBatchLoadsWithItsGrind() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_ground.snbt");
        assertEquals(new CoffeeBatch(Species.ROBUSTA, FruitGrade.FINE, 1.8, 66.0)
                .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42))
                .withGrind(new Grind(GrindSize.FINE, 54.0)), batch);
        assertFalse(batch.brew().isPresent(), "ground coffee saved before brewing existed loads as unbrewed");
    }

    @Test
    void brewedBatchLoadsWithItsBrew() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_brewed.snbt");
        assertEquals(new CoffeeBatch(Species.ROBUSTA, FruitGrade.FINE, 1.8, 66.0)
                .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42))
                .withGrind(new Grind(GrindSize.FINE, 54.0))
                .withBrew(new Brew(30, 500, 410)), batch);
    }

    @Test
    void brewSavedWithoutAScaleGetsThePourOversOwn() throws Exception {
        Brew brew = decodeBatch("coffee_batch_brewed.snbt").brew().orElseThrow();
        assertEquals(PourOver.brewScale(30, 500), brew.scale());
    }

    @Test
    void brewKeepsAScaleOfItsOwn() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_brewed_other_scale.snbt");
        assertEquals(new Brew(30, 500, 410, 0.5), batch.brew().orElseThrow());
        assertRoundTrip(BatchCodecs.BATCH, batch);
    }

    @Test
    void brewWithThePourOversScaleIsSavedAsBefore() {
        CoffeeBatch batch = new CoffeeBatch(Species.ROBUSTA, FruitGrade.FINE, 1.8, 66.0)
                .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42))
                .withGrind(new Grind(GrindSize.FINE, 54.0)).withBrew(new Brew(30, 500, 410));
        CompoundTag saved = (CompoundTag) BatchCodecs.BATCH.encodeStart(NbtOps.INSTANCE, batch).getOrThrow();
        assertFalse(saved.getCompoundOrEmpty("brew").contains("scale"), "no new field for the pour-over's brews");
    }

    @Test
    void brewedBatchSavedBeforeExtractionLoadsUnmeasured() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_before_extraction.snbt");
        assertEquals(new CoffeeBatch(Species.ARABICA, FruitGrade.SPECIALTY, 1.6, 88.0)
                .withRoast(new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, 0.6))
                .withGrind(new Grind(GrindSize.MEDIUM, 76.0))
                .withBrew(new Brew(15, 250, 207)), batch);
        assertFalse(batch.extraction().isPresent(), "a cup saved before extraction was measured has none");
    }

    @Test
    void extractedBatchLoadsWithItsExtraction() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_extracted.snbt");
        assertEquals(Optional.of(new Extraction(21.3, 1.28, Flavour.BALANCED)), batch.extraction());
    }

    @Test
    void roastWithoutDefectLoadsAsNoDefect() throws Exception {
        CoffeeBatch batch = decodeBatch("coffee_batch_roasted_no_defect.snbt");
        assertEquals(Optional.of(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42)), batch.roast());
    }

    @Test
    void dryingHistorySavedBeforeStartQualityHasNoStartQuality() throws Exception {
        DryingHistory history = decode(BatchCodecs.DRYING, "drying_history_before_start_quality.snbt");
        assertEquals(new DryingHistory(10.4, 1.2, OptionalDouble.empty()), history);
    }

    @Test
    void currentDryingHistoryKeepsStartQuality() throws Exception {
        DryingHistory history = decode(BatchCodecs.DRYING, "drying_history_current.snbt");
        assertEquals(new DryingHistory(10.4, 1.2, 70.0), history);
    }

    // ---- Current-shape data encodes exactly as before --------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"coffee_batch_before_roast.snbt", "coffee_batch_roasted_burnt.snbt", "coffee_batch_brewed.snbt",
            "coffee_batch_before_extraction.snbt", "coffee_batch_extracted.snbt"})
    void batchEncodesToTheSavedShape(String fixture) throws Exception {
        CompoundTag saved = fixture(fixture);
        CoffeeBatch batch = BatchCodecs.BATCH.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(saved, BatchCodecs.BATCH.encodeStart(NbtOps.INSTANCE, batch).getOrThrow());
    }

    @Test
    void currentDryingHistoryEncodesToTheSavedShape() throws Exception {
        CompoundTag saved = fixture("drying_history_current.snbt");
        DryingHistory history = BatchCodecs.DRYING.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(saved, BatchCodecs.DRYING.encodeStart(NbtOps.INSTANCE, history).getOrThrow());
    }

    // ---- Round trips -----------------------------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"coffee_batch_before_quality.snbt", "coffee_batch_before_roast.snbt",
            "coffee_batch_roasted_burnt.snbt", "coffee_batch_roasted_no_defect.snbt", "coffee_batch_ground.snbt",
            "coffee_batch_brewed.snbt", "coffee_batch_before_extraction.snbt", "coffee_batch_extracted.snbt"})
    void batchRoundTripsThroughTheCodec(String fixture) throws Exception {
        CoffeeBatch batch = decodeBatch(fixture);
        assertRoundTrip(BatchCodecs.BATCH, batch);
    }

    @ParameterizedTest
    @ValueSource(strings = {"coffee_batch_before_quality.snbt", "coffee_batch_before_roast.snbt",
            "coffee_batch_roasted_burnt.snbt", "coffee_batch_roasted_no_defect.snbt", "coffee_batch_ground.snbt",
            "coffee_batch_brewed.snbt", "coffee_batch_before_extraction.snbt", "coffee_batch_extracted.snbt"})
    void batchRoundTripsThroughTheStreamCodec(String fixture) throws Exception {
        CoffeeBatch batch = decodeBatch(fixture);
        ByteBuf buf = Unpooled.buffer();
        BatchCodecs.BATCH_STREAM.encode(buf, batch);
        assertEquals(batch, BatchCodecs.BATCH_STREAM.decode(buf));
        assertEquals(0, buf.readableBytes(), "the stream codec reads exactly what it wrote");
    }

    @Test
    void dryingHistoryRoundTripsThroughTheCodec() throws Exception {
        assertRoundTrip(BatchCodecs.DRYING, new DryingHistory(10.4, 1.2, 70.0));
        assertRoundTrip(BatchCodecs.DRYING, new DryingHistory(10.4, 1.2, OptionalDouble.empty()));
    }

    // Each form a lot takes from picked cherries to a roast, made by the rules themselves, as a stack would save it
    @Test
    void aLotSurvivesASaveAtEveryStepFromCherriesToRoast() {
        CoffeeBatch picked = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE);
        DryingState rack = DryingState.fresh(picked.species());
        DryingConditions sun = new DryingConditions(0.8F, 0.4F, true, false, false);
        List<CoffeeBatch> batches = new ArrayList<>(List.of(picked));
        List<DryingHistory> histories = new ArrayList<>();
        double start = DryingBatches.startQuality(picked, Optional.empty());
        while (DryingSimulator.status(rack) != DryingStatus.DRIED) {
            DryingSimulator.step(rack, picked.species(), picked.sourceGrade(), sun, DryingSimulator.TICKS_PER_DAY / 24);
            batches.add(DryingBatches.toBatch(rack, picked, start));
            histories.add(DryingBatches.history(rack, start));
        }
        CoffeeBatch green = batches.getLast();
        assertTrue(DryingBatches.hullable(green));

        RoastInput input = RoastBatches.input(green);
        RoastState pan = RoastState.charge(input);
        while (pan.phase() != RoastPhase.DEVELOPING) {
            RoastSimulator.tick(input, pan, RoastHeat.MEDIUM.level());
            if (pan.ticks % RoastSimulator.TICKS_PER_SECOND == 0) {
                batches.add(RoastBatches.toBatch(green, pan));
            }
        }
        batches.add(RoastBatches.toBatch(green, pan));
        assertTrue(batches.getLast().roast().isPresent());

        for (CoffeeBatch batch : batches) {
            assertRoundTrip(BatchCodecs.BATCH, batch);
            ByteBuf buf = Unpooled.buffer();
            BatchCodecs.BATCH_STREAM.encode(buf, batch);
            assertEquals(batch, BatchCodecs.BATCH_STREAM.decode(buf));
        }
        for (DryingHistory history : histories) {
            assertRoundTrip(BatchCodecs.DRYING, history);
        }
    }

    // ---- Malformed data is rejected, not thrown --------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {
            "{species: \"arabica\", source_grade: \"fine\", moisture: 140.0d}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: -1.0d}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 11.5d, quality: 101.0d}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 11.5d, quality: -0.5d}",
            "{species: \"mystery\", source_grade: \"fine\", moisture: 11.5d}",
            "{species: \"arabica\", source_grade: \"legendary\", moisture: 11.5d}",
            "{species: \"arabica\", source_grade: \"fine\"}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 11.5d, roast: {outcome: \"scorched\", development: 1d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 11.5d, roast: {outcome: \"medium\", development: -1d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 11.5d, roast: {outcome: \"medium\", defect: \"burnt\", development: 1d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 11.5d, grind: {size: \"fine\", consistency: 54.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"powder\", consistency: 54.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 120.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, brew: {dose: 15.0d, water: 250.0d, seconds: 180.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, brew: {dose: 15.0d, water: 0.0d, seconds: 180.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, brew: {dose: -15.0d, water: 250.0d, seconds: 180.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, brew: {dose: 15.0d, water: 250.0d}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, extraction: {yield: 20.0d, strength: 1.2d, flavour: \"balanced\"}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, brew: {dose: 15.0d, water: 250.0d, seconds: 180.0d}, extraction: {yield: 120.0d, strength: 1.2d, flavour: \"balanced\"}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, brew: {dose: 15.0d, water: 250.0d, seconds: 180.0d}, extraction: {yield: 20.0d, strength: 1.2d, flavour: \"tasty\"}}",
            "{species: \"arabica\", source_grade: \"fine\", moisture: 1.5d, roast: {outcome: \"medium\", development: 1d}, grind: {size: \"fine\", consistency: 54.0d}, brew: {dose: 15.0d, water: 250.0d, seconds: 180.0d}, extraction: {yield: 20.0d, strength: -1.2d, flavour: \"balanced\"}}",
    })
    void malformedBatchFailsToDecode(String snbt) throws Exception {
        assertDecodeFails(BatchCodecs.BATCH, tag(snbt));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{lowest_moisture: 120.0d, spoilage: 1.2d}",
            "{lowest_moisture: -1.0d, spoilage: 1.2d}",
            "{lowest_moisture: 10.4d, spoilage: -1.2d}",
            "{lowest_moisture: 10.4d, spoilage: 1.2d, start_quality: 150.0d}",
    })
    void malformedDryingHistoryFailsToDecode(String snbt) throws Exception {
        assertDecodeFails(BatchCodecs.DRYING, tag(snbt));
    }

    // ---- Helpers ---------------------------------------------------------------------------------------------------

    private static CoffeeBatch decodeBatch(String fixture) throws Exception {
        return decode(BatchCodecs.BATCH, fixture);
    }

    private static <A> A decode(Codec<A> codec, String fixture) throws Exception {
        return codec.parse(NbtOps.INSTANCE, fixture(fixture)).getOrThrow();
    }

    private static <A> void assertRoundTrip(Codec<A> codec, A value) {
        Tag encoded = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
        assertEquals(value, codec.parse(NbtOps.INSTANCE, encoded).getOrThrow());
    }

    private static <A> void assertDecodeFails(Codec<A> codec, Tag tag) {
        DataResult<A> result = codec.parse(NbtOps.INSTANCE, tag);
        assertTrue(result.error().isPresent(), "should be rejected: " + tag);
        assertFalse(result.result().isPresent());
    }

    private static CompoundTag fixture(String name) throws IOException, CommandSyntaxException {
        try (InputStream in = BatchCodecsTest.class.getResourceAsStream("/fixtures/batch/" + name)) {
            if (in == null) {
                throw new IllegalStateException("missing fixture " + name);
            }
            return tag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static CompoundTag tag(String snbt) throws CommandSyntaxException {
        return TagParser.parseCompoundFully(snbt);
    }
}
