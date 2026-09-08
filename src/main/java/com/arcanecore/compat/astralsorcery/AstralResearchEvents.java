package com.arcanecore.compat.astralsorcery;

import java.lang.reflect.Field;

import com.arcanecore.ArcaneCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import thaumcraft.api.research.ResearchEvent;

@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class AstralResearchEvents {
    private AstralResearchEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            AstralResearchProgression.onPlayerTick(event.player);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        AstralResearchProgression.observeThaumometer(player, player.getHeldItem(event.getHand()), event.getPos());
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack scanner = player.getHeldItem(event.getHand());
        AstralResearchProgression.observeScannerUse(player, scanner);
    }

    @SubscribeEvent
    public static void onEntityInteract(EntityInteractEvent event) {
        if (event != null && event.getEntityPlayer() != null) {
            AstralResearchProgression.observeEntityInteract(
                    event.getEntityPlayer(), event.getTarget());
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack crafted = null;
        try {
            Field field = event.getClass().getField("crafting");
            Object value = field.get(event);
            if (value instanceof ItemStack) crafted = (ItemStack) value;
        } catch (Throwable ignored) {
        }
        AstralResearchProgression.observeCraft(event.player, crafted);
    }

    @SubscribeEvent
    public static void unlockDiscoveryWhenClicked(ResearchEvent.Research event) {
        String key = event.getResearchKey();
        EntityPlayer player = event.getPlayer();
        if (AstralResearchCategoryRegistration.DISCOVERY_KEY.equals(key)) {
            if (!AstralResearchProgression.canUnlockDiscovery(player)) {
                return;
            }
            event.setCanceled(true);
            AstralResearchProgression.unlockDiscovery(player);
            return;
        }
        if (!AstralResearchProgression.isActionResearch(key)) {
            return;
        }
        event.setCanceled(true);
        AstralResearchProgression.beginResearch(player, key);
        if (AstralResearchProgression.hasActionCompleted(player, key)) {
            AstralResearchProgression.completeActionResearch(player, key);
        }
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void arcaneCore$onItemCrafted(
            net.minecraftforge.fml.common.gameevent.PlayerEvent.ItemCraftedEvent event) {
        if (event != null && event.player != null && event.crafting != null) {
            AstralResearchCraftProgression.onCrafted(event.player, event.crafting);
        }
    }
}
