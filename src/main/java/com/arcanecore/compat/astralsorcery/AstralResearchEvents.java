package com.arcanecore.compat.astralsorcery;

import java.lang.reflect.Field;

import com.arcanecore.ArcaneCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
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
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack scanner = player.getHeldItem(event.getHand());
        AstralResearchProgression.observeScannerUse(player, scanner);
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
        AstralResearchCraftProgression.onCrafted(event.player, crafted);
    }

    @SubscribeEvent
    public static void unlockDiscoveryWhenClicked(ResearchEvent.Research event) {
        // Let Thaumcraft perform its normal research action, then make sure
        // the server-side knowledge state records the Astral entry as started.
        // The crafting gate reads this same state, so a research that is already
        // unlocked in the handbook cannot deadlock its own recipe.
        EntityPlayer player = null;
        String key = null;
        try {
            for (Field field : event.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(event);
                if (value instanceof EntityPlayer) {
                    player = (EntityPlayer) value;
                } else if (value instanceof String && key == null) {
                    key = (String) value;
                }
            }
        } catch (Throwable ignored) {
            // Do not interfere with the native research event on old builds.
        }
        if (player != null && key != null
                && AstralResearchProgression.isAstralResearchKey(key)
                && AstralResearchProgression.canOpen(player,
                thaumcraft.api.research.ResearchCategories.getResearch(key))) {
            AstralResearchProgression.beginResearch(player, key);
        }
    }

}
