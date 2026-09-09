package com.arcanecore.compat.astralsorcery;

import com.arcanecore.ArcaneCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Forge event bridge for Astral objects that are not handled by a Mixin. */
public final class AstralResearchGateEvents {
    public AstralResearchGateEvents() {
    }

    @SubscribeEvent
    public void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        // The gate and progression observers must see the exact crafted NBT
        // before any completion attempt. This is what distinguishes the five
        // attuned itemwand researches.
        AstralResearchProgression.observeCraft(event.player, event.crafting);
        AstralResearchCraftProgression.onCrafted(event.player, event.crafting);
        AstralResearchGate.unlockForStack(event.player, event.crafting);
    }

    @SubscribeEvent
    public void onConstellationPaperPickup(EntityItemPickupEvent event) {
        ItemStack stack = event.getItem().getItem();
        if (AstralResearchGate.isConstellationPaper(stack)) {
            AstralResearchGate.unlockForStack(event.getEntityPlayer(), stack);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack held = player.getHeldItem(event.getHand());
        boolean placingBlock = held != null && !held.isEmpty()
                && held.getItem() instanceof ItemBlock;
        // ItemBlock use is placement, so the held item itself is not gated here.
        // The block being clicked is always checked separately: otherwise a
        // player holding any block item could still open a locked Astral GUI.
        boolean targetLocked = AstralResearchGate.isResearchLocked(
                player, event.getWorld(), event.getPos());
        boolean heldLocked = !placingBlock
                && AstralResearchGate.isResearchLocked(player, held);
        if (targetLocked || heldLocked) {
            event.setCanceled(true);
            tellLocked(player);
        }
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack held = player.getHeldItem(event.getHand());
        // RightClickItem is also fired when an ItemBlock is placed into air.
        // Let placement through; gate only actual Astral item use.
        if (!(held.getItem() instanceof ItemBlock)
                && AstralResearchGate.isResearchLocked(player, held)) {
            event.setCanceled(true);
            tellLocked(player);
        }
    }

    private void tellLocked(EntityPlayer player) {
        if (!player.world.isRemote) {
            player.sendStatusMessage(new TextComponentTranslation(
                    "arcane_core.astral.research_locked"), true);
        }
    }
}
