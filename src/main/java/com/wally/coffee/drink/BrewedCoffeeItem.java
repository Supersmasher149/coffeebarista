package com.wally.coffee.drink;

import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drink.Dose;
import com.wally.coffee.sim.drink.Drink;
import com.wally.coffee.sim.drink.Drinking;
import com.wally.coffee.sim.drink.Feeling;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A cup of coffee, drunk like a potion. The rules in {@link Drinking} decide from the cup's batch what drinking it does;
 * this class turns that into status effects. The empty cup comes back through the item's use remainder.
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
            case ENERGY -> MobEffects.SPEED;
            case FOCUS -> MobEffects.HASTE;
            case QUEASY -> MobEffects.HUNGER;
            case JITTERS -> MobEffects.MINING_FATIGUE;
            case SLUGGISH -> MobEffects.SLOWNESS;
        };
    }

    /** The status effect one dose becomes. */
    public static MobEffectInstance effect(Dose dose) {
        return new MobEffectInstance(effect(dose.feeling()), dose.seconds() * 20, dose.level() - 1);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        // Read the cup before the consumable takes it
        Drink drink = drink(stack);
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            for (Dose dose : drink.doses()) {
                entity.addEffect(effect(dose));
            }
        }
        return result;
    }
}
