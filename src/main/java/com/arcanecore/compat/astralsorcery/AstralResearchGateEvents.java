package com.arcanecore.compat.astralsorcery;

import com.arcanecore.ArcaneCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Forge event bridge for Astral objects that are not handled by a Mixin. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class AstralResearchGateEvents {
    public AstralResearchGateEvents() {
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        AstralResearchGate.unlockForStack(event.player, event.crafting);
    }

    @SubscribeEvent
    public static void onConstellationPaperPickup(EntityItemPickupEvent event) {
        ItemStack stack = event.getItem().getItem();
        if (AstralResearchGate.isConstellationPaper(stack)) {
            AstralResearchGate.unlockForStack(event.getEntityPlayer(), stack);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack held = player.getHeldItem(event.getHand());
        // Only gate the item/block the player is actually trying to use or place.
        // Do not gate the block being looked at: that would cancel empty-hand
        // interaction and every ordinary block placement on an Astral block.
        if (AstralResearchGate.isResearchLocked(player, held)) {
            event.setCanceled(true);
            tellLocked(player);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        if (AstralResearchGate.isResearchLocked(player, player.getHeldItem(event.getHand()))) {
            event.setCanceled(true);
            tellLocked(player);
        }
    }

    private static void tellLocked(EntityPlayer player) {
        if (!player.world.isRemote) {
            player.sendStatusMessage(new TextComponentTranslation(
                    "arcane_core.astral.research_locked"), true);
        }
    }
}
