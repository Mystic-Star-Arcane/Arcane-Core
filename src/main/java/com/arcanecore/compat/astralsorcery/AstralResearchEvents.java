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
        if (event == null) {
            return;
        }
        // ResearchEvent.Research exposes the key directly. The player field is
        // inherited from ResearchEvent, so walk the class hierarchy instead of
        // inspecting only ResearchEvent.Research's declared fields.
        EntityPlayer player = findResearchEventPlayer(event);
        String key = event.getResearchKey();
        if (player == null || key == null || player.world == null || player.world.isRemote) {
            return;
        }
        thaumcraft.api.research.ResearchEntry entry =
                thaumcraft.api.research.ResearchCategories.getResearch(key);
        if (AstralResearchProgression.isAstralResearch(entry)
                && AstralResearchProgression.canOpen(player, entry)) {
            AstralResearchProgression.beginResearch(player, key);
        }
    }

    private static EntityPlayer findResearchEventPlayer(ResearchEvent event) {
        Class<?> type = event.getClass();
        while (type != null) {
            for (Field field : type.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(event);
                    if (value instanceof EntityPlayer) {
                        return (EntityPlayer) value;
                    }
                } catch (Throwable ignored) {
                    // Continue through the event's superclass fields.
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }

}
