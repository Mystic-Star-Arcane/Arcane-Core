package com.arcanecore.handler;

import com.arcanecore.botania.BotaniaApplieSparkColorAccess;
import com.arcanecore.botania.BotaniaApplieSparkColorSupport;
import com.arcanecore.botania.BotaniaSparkColorAccess;
import com.arcanecore.botania.BotaniaSparkColorSupport;
import com.arcanecore.botania.BotaniverseSparkColorAccess;
import com.arcanecore.botania.BotaniverseSparkColorSupport;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import vazkii.botania.api.corporea.ICorporeaSpark;

/** Ensures reset items reach every spark entity interaction path. */
@Mod.EventBusSubscriber(modid = "arcane_core")
public final class SparkColorInteractionHandler {
    private SparkColorInteractionHandler() {
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        final ItemStack held = event.getEntityPlayer().getHeldItem(event.getHand());
        if (!BotaniaSparkColorSupport.isSnowball(held)) {
            return;
        }

        final Entity target = event.getTarget();
        boolean handled = false;
        if (target instanceof BotaniaSparkColorAccess) {
            handled = BotaniaSparkColorSupport.tryColorSpark(
                    event.getEntityPlayer(), event.getHand(), target);
        } else if (target instanceof BotaniaApplieSparkColorAccess) {
            handled = BotaniaApplieSparkColorSupport.tryColorSpark(
                    event.getEntityPlayer(), event.getHand(), target);
        } else if (target instanceof BotaniverseSparkColorAccess) {
            handled = BotaniverseSparkColorSupport.tryColorSpark(
                    event.getEntityPlayer(), event.getHand(), target);
        } else if (target instanceof ICorporeaSpark) {
            handled = BotaniaSparkColorSupport.tryColorCorporeaSpark(
                    event.getEntityPlayer(), event.getHand(), target);
        }

        if (handled) {
            event.setCanceled(true);
        }
    }
}
