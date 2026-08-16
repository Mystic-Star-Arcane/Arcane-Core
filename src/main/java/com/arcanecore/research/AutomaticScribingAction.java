package com.arcanecore.research;

import com.arcanecore.item.ItemAutoScribingTools;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Shared server/client-safe action used by both research-table Mixins. */
public final class AutomaticScribingAction {
    private static final int USE_COOLDOWN_TICKS = 20;
    private static final String LAST_ACTION_TICK = "arcane_core_last_scribing_tick";

    private AutomaticScribingAction() {
    }

    /** Returns true when the held stack is the automatic tool and the action is consumed. */
    public static boolean tryUse(EntityPlayer player, ItemStack tool) {
        if (!player.isSneaking() || !ItemAutoScribingTools.isOurStack(tool)) {
            return false;
        }
        long currentTick = player.world.getTotalWorldTime();
        if (player.getEntityData().hasKey(LAST_ACTION_TICK, 4)
                && player.getEntityData().getLong(LAST_ACTION_TICK) == currentTick) {
            return true;
        }
        // The table block hook and the Forge right-click hook can both receive
        // the same click. Mark it before processing so the action is idempotent.
        player.getEntityData().setLong(LAST_ACTION_TICK, currentTick);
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
