package com.wally.coffee.advancement;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * {@code coffeebarista:processed_coffee}: a player got coffee out of a station by working it, such as dried cherries off a
 * rack, a roast off the pan, the grinder's last turn or a filled cup. Vanilla only sees the item once it is picked up, and
 * cannot tell a station's work from a stack moved out of a chest. The optional {@code item} predicate matches what came out.
 */
public class ProcessedCoffeeTrigger extends SimpleCriterionTrigger<ProcessedCoffeeTrigger.TriggerInstance> {
    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    /** Fires for the player who worked the station; does nothing for a fake or client-side player. */
    public void trigger(Player player, ItemStack made) {
        if (player instanceof ServerPlayer server && !made.isEmpty()) {
            this.trigger(server, instance -> instance.matches(made));
        }
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, Optional<ItemPredicate> item)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                ItemPredicate.CODEC.optionalFieldOf("item").forGetter(TriggerInstance::item))
                .apply(i, TriggerInstance::new));

        public boolean matches(ItemStack made) {
            return this.item.isEmpty() || this.item.get().test(made);
        }
    }
}
