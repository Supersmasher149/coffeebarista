package com.wally.coffee.gametest;

import java.util.Map;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.wally.coffee.drink.BrewedCoffeeItem;
import com.wally.coffee.registry.ModCreativeTabs;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.drink.Dose;
import com.wally.coffee.sim.drink.Drink;
import com.wally.coffee.sim.drink.Drinking;
import com.wally.coffee.sim.drink.Verdict;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.GameType;

import static com.wally.coffee.gametest.GameTestSupport.*;
import static com.wally.coffee.gametest.PlantGameTests.*;
import static com.wally.coffee.gametest.DryingGameTests.*;
import static com.wally.coffee.gametest.RoastGameTests.*;
import static com.wally.coffee.gametest.GrindGameTests.*;
import static com.wally.coffee.gametest.BrewGameTests.*;
import static com.wally.coffee.gametest.AdvancementGameTests.*;

// Drinking coffee
final class DrinkGameTests {
    private DrinkGameTests() {}

    static void addTests() {
        test("drinking_coffee_lifts_and_returns_the_cup", DrinkGameTests::drinkingCoffeeLiftsAndReturnsTheCup);
        test("bad_coffee_gives_a_mild_penalty", DrinkGameTests::badCoffeeGivesAMildPenalty);
        test("coffee_without_extraction_is_drinkable", DrinkGameTests::coffeeWithoutExtractionIsDrinkable);
    }

    // Drinks one cup from the stack the way finishing the drink animation does, and returns what is left in the hand
    static ItemStack drinkOne(Player player, ItemStack stack) {
        return stack.finishUsingItem(player.level(), player);
    }

    // The player has each of the drink's effects at its level, and nothing else
    static void assertFeels(GameTestHelper helper, Player player, Drink drink) {
        helper.assertValueEqual(player.getActiveEffects().size(), drink.doses().size(), "number of effects");
        for (Dose dose : drink.doses()) {
            MobEffectInstance effect = player.getEffect(BrewedCoffeeItem.effect(dose.feeling()));
            helper.assertTrue(effect != null, "feels " + dose.feeling().id());
            helper.assertValueEqual(effect.getAmplifier(), dose.level() - 1, dose.feeling().id() + " level");
            helper.assertTrue(Math.abs(effect.getDuration() - dose.seconds() * 20) <= 1, dose.feeling().id() + " lasts " + effect.getDuration());
        }
    }

    private static void drinkingCoffeeLiftsAndReturnsTheCup(GameTestHelper helper) {
        ItemStack coffee = ModCreativeTabs.brewedSample().copyWithCount(2);
        helper.assertValueEqual(coffee.getUseAnimation(), UseAnim.DRINK, "drunk, not eaten");
        Drink drink = Drinking.drink(coffee.get(ModDataComponents.BATCH.get()));
        helper.assertValueEqual(drink.verdict(), Verdict.ORDINARY, "the ordinary cup");

        // A mock player, which drops the extra empty cup that a server player puts in its inventory when more cups are left
        // in the hand; vanilla handles that, as for honey bottles. The last cup turns into the empty cup in the hand.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(20);
        ItemStack left = drinkOne(player, coffee);
        helper.assertTrue(left.is(ModItems.BREWED_COFFEE.get()) && left.getCount() == 1, "one cup drunk from two, got " + left);
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED) && player.hasEffect(MobEffects.DIG_SPEED), "an ordinary cup lifts");
        assertFeels(helper, player, drink);
        helper.assertTrue(player.getActiveEffects().stream().allMatch(e -> e.getEffect().value().isBeneficial()), "and only lifts");

        ItemStack last = drinkOne(player, left);
        helper.assertTrue(last.is(ModItems.COFFEE_CUP.get()) && last.getCount() == 1, "the last cup leaves the empty cup in the hand, got " + last);

        // Great coffee: a balanced cup of fine beans lifts more and longer
        Player gourmet = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack great = new ItemStack(ModItems.BREWED_COFFEE.get());
        great.set(ModDataComponents.BATCH.get(), ModCreativeTabs.brewedSample().get(ModDataComponents.BATCH.get()).withQuality(75));
        Drink greatDrink = BrewedCoffeeItem.drink(great);
        helper.assertValueEqual(greatDrink.verdict(), Verdict.GREAT, "fine coffee brewed right");
        drinkOne(gourmet, great);
        assertFeels(helper, gourmet, greatDrink);
        helper.assertTrue(gourmet.getEffect(MobEffects.DIG_SPEED).getAmplifier() > player.getEffect(MobEffects.DIG_SPEED).getAmplifier(), "stronger focus");
        helper.succeed();
    }

    private static void badCoffeeGivesAMildPenalty(GameTestHelper helper) {
        CoffeeBatch balanced = ModCreativeTabs.brewedSample().get(ModDataComponents.BATCH.get());
        Map<Flavour, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> expected = Map.of(
                Flavour.SOUR, MobEffects.HUNGER, Flavour.BITTER, MobEffects.DIG_SLOWDOWN, Flavour.WEAK, MobEffects.MOVEMENT_SLOWDOWN);
        for (var entry : expected.entrySet()) {
            Extraction measured = balanced.extraction().orElseThrow();
            ItemStack cup = new ItemStack(ModItems.BREWED_COFFEE.get());
            cup.set(ModDataComponents.BATCH.get(), balanced.withExtraction(new Extraction(measured.yield(), measured.strength(), entry.getKey())));
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.assertTrue(drinkOne(player, cup).is(ModItems.COFFEE_CUP.get()), entry.getKey().id() + " cup is still drunk");
            helper.assertTrue(player.hasEffect(entry.getValue()), entry.getKey().id() + " cup's penalty");
            helper.assertTrue(!player.hasEffect(MobEffects.DIG_SPEED) && !player.hasEffect(MobEffects.MOVEMENT_SPEED), entry.getKey().id() + " cup gives no lift");
            MobEffectInstance penalty = player.getEffect(entry.getValue());
            helper.assertTrue(penalty.getAmplifier() == 0 && penalty.getDuration() <= 30 * 20, entry.getKey().id() + " penalty is mild: " + penalty);
        }

        // A defective roast tastes of its defect, however it was brewed
        ItemStack burnt = new ItemStack(ModItems.BREWED_COFFEE.get());
        burnt.set(ModDataComponents.BATCH.get(), PourOver.brew(HandGrinder.grind(BURNT_ROAST, GrindSize.MEDIUM), 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        drinkOne(player, burnt);
        helper.assertTrue(player.hasEffect(MobEffects.HUNGER) && !player.hasEffect(MobEffects.DIG_SPEED), "burnt coffee turns the stomach");
        helper.succeed();
    }

    private static void coffeeWithoutExtractionIsDrinkable(GameTestHelper helper) {
        // A cup brewed before extraction existed, as an old save loads it
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved;
        try {
            saved = TagParser.parseTag("""
                    {id: "coffeebarista:brewed_coffee", count: 1, components: {"coffeebarista:coffee_batch":
                        {species: "arabica", source_grade: "standard", moisture: 1.6d, quality: 45.0d,
                         roast: {outcome: "medium", defect: "none", development: 1.8d},
                         grind: {size: "medium", consistency: 76.0d}, brew: {dose: 15.0d, water: 250.0d, seconds: 210.0d}}}}""");
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        ItemStack old = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        CoffeeBatch oldBatch = old.get(ModDataComponents.BATCH.get());
        helper.assertTrue(oldBatch.extraction().isEmpty(), "saved without an extraction");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(drinkOne(player, old).is(ModItems.COFFEE_CUP.get()), "the old cup is drunk");
        assertFeels(helper, player, Drinking.drink(oldBatch));
        helper.assertTrue(player.hasEffect(MobEffects.DIG_SPEED), "an old ordinary cup still lifts");

        // A cup with no batch at all, as /give makes it
        Player another = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(drinkOne(another, new ItemStack(ModItems.BREWED_COFFEE.get())).is(ModItems.COFFEE_CUP.get()), "the bare cup is drunk");
        assertFeels(helper, another, Drinking.plain());
        helper.succeed();
    }
}
