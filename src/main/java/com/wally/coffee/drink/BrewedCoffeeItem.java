package com.wally.coffee.drink;

import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drink.Dose;
import com.wally.coffee.sim.drink.Drink;
import com.wally.coffee.sim.drink.Drinking;
import com.wally.coffee.sim.drink.Feeling;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * A cup of coffee, drunk like a potion. The rules in {@link Drinking} decide from the cup's batch what drinking it does;
 * this class turns that into status effects. On 1.21.1 (no Consumables or usingConvertsTo on items) it also drinks like a
 * potion and hands back the empty cup itself.
 */
public class BrewedCoffeeItem extends Item {
    public BrewedCoffeeItem(Item.Properties properties) {
        super(properties);
    }

    /** What drinking this cup does: from its batch, or a plain ordinary cup if it has none. */
    public static Drink drink(ItemStack cup) {
        CoffeeBatch batch = cup.get(ModDataComponents.BATCH.get());
        return batch == null ? Drinking.plain() : Drinking.drink(batch);
    }

    /** The status effect a feeling becomes. */
    public static Holder<MobEffect> effect(Feeling feeling) {
        return switch (feeling) {
            case ENERGY -> MobEffects.MOVEMENT_SPEED;
            case FOCUS -> MobEffects.DIG_SPEED;
            case QUEASY -> MobEffects.HUNGER;
            case JITTERS -> MobEffects.DIG_SLOWDOWN;
            case SLUGGISH -> MobEffects.MOVEMENT_SLOWDOWN;
        };
    }

    /** The status effect one dose becomes. */
    public static MobEffectInstance effect(Dose dose) {
        return new MobEffectInstance(effect(dose.feeling()), dose.seconds() * 20, dose.level() - 1);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        // Read the cup before it is used up
        Drink drink = drink(stack);
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            for (Dose dose : drink.doses()) {
                entity.addEffect(effect(dose));
            }
        }
        if (entity instanceof Player player && player.hasInfiniteMaterials()) {
            return result;
        }
        // The empty cup comes back: in place of the last cup, otherwise into the inventory or on the ground
        ItemStack cup = new ItemStack(ModItems.COFFEE_CUP.get());
        if (result.isEmpty()) {
            return cup;
        }
        if (entity instanceof Player player && !level.isClientSide()) {
            if (!player.getInventory().add(cup)) {
                player.drop(cup, false);
            }
        }
        return result;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public SoundEvent getEatingSound() {
        return SoundEvents.GENERIC_DRINK;
    }
}
