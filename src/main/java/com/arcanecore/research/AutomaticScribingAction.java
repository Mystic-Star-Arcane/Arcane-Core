package com.arcanecore.research;

import com.arcanecore.item.ItemAutoScribingTools;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Shared server/client-safe action used by both research-table Mixins. */
public final class AutomaticScribingAction {
    private static final int USE_COOLDOWN_TICKS = 20;

    private AutomaticScribingAction() {
    }

    /** Returns true when the held stack is the automatic tool and the action is consumed. */
    public static boolean tryUse(EntityPlayer player, ItemStack tool) {
        if (!player.isSneaking() || !ItemAutoScribingTools.isOurStack(tool)) {
            return false;
        }
        if (player.getCooldownTracker().hasCooldown(tool.getItem())) {
            return true;
        }

        if (!player.world.isRemote) {
            int inspirations = Math.min(
                    ItemAutoScribingTools.getRemainingDurability(tool),
                    ThaumcraftResearchAdapter.getMaximumAvailableInspiration(player)
            );
            if (inspirations > 0) {
                ThaumcraftResearchAdapter.grantRandomKnowledge(player, inspirations);
                // setItemDamage leaves the stack present even at max damage.
                tool.setItemDamage(Math.min(
                        ItemAutoScribingTools.MAX_DURABILITY,
                        tool.getItemDamage() + inspirations
                ));
            }
        }

        player.getCooldownTracker().setCooldown(tool.getItem(), USE_COOLDOWN_TICKS);
        return true;
    }
}
