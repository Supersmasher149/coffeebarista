package com.wally.coffee.guide;

import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

// The guide: using it opens the guide screen on the player's own client. Nothing is sent from the server. The screen is
// client-only code, which this class must not name, so the client's entry point hands it over at start-up.
public class GuideBookItem extends Item {
    private static Runnable screen = () -> {};

    public GuideBookItem(Item.Properties properties) {
        super(properties);
    }

    /** Called once by the client's entry point; a dedicated server never does. */
    public static void openWith(Runnable opener) {
        screen = opener;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            screen.run();
        } else {
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}
