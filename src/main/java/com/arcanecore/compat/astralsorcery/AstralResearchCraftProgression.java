package com.arcanecore.compat.astralsorcery;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.capabilities.ThaumcraftCapabilities;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategory;
import thaumcraft.api.research.ResearchEntry;
import thaumcraft.api.research.ResearchStage;

/** Handles craft-based Astral research prerequisites without inventory submission. */
public final class AstralResearchCraftProgression {
    private static final String ACTION_TAG = "arcane_core_astral_actions";

    private AstralResearchCraftProgression() {
    }

    public static boolean areRequirementsComplete(EntityPlayer player, ResearchEntry entry) {
        if (player == null || entry == null
                || !AstralResearchCategoryRegistration.CATEGORY.equals(entry.getCategory())) {
            return true;
        }
        ResearchStage[] stages = entry.getStages();
        if (stages == null || stages.length == 0 || stages[0] == null) {
            return true;
        }
        String[] requirements = stages[0].getResearch();
        if (requirements == null) {
            return true;
        }
        for (String requirement : requirements) {
            if (requirement != null
                    && requirement.startsWith(AstralResearchCategoryRegistration.CRAFT_REQUIREMENT_PREFIX)
                    && !isComplete(player, requirement)) {
                return false;
            }
        }
        return true;
    }

    public static void onCrafted(EntityPlayer player, ItemStack crafted) {
        if (player == null || crafted == null || crafted.isEmpty()
                || player.world == null || player.world.isRemote) {
            return;
        }
        ResearchCategory category = ResearchCategories.getResearchCategory(
                AstralResearchCategoryRegistration.CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        for (ResearchEntry marker : category.research.values()) {
            String key = marker.getKey();
            if (key == null
                    || !key.startsWith(AstralResearchCategoryRegistration.CRAFT_REQUIREMENT_PREFIX)
                    || !matches(marker, crafted)) {
                continue;
            }
            complete(player, key);
        }
    }

    private static boolean matches(ResearchEntry marker, ItemStack crafted) {
        Object[] icons = marker.getIcons();
        if (icons == null) {
            return false;
        }
        for (Object icon : icons) {
            if (icon instanceof ItemStack
                    && ItemStack.areItemsEqual((ItemStack) icon, crafted)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isComplete(EntityPlayer player, String key) {
        try {
            IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
            if (knowledge != null && knowledge.isResearchComplete(key)) {
                return true;
            }
        } catch (Throwable ignored) {
            // Fall through to the local marker for compatibility with old saves.
        }
        NBTTagCompound actions = player.getEntityData().getCompoundTag(ACTION_TAG);
        return actions.getBoolean(key);
    }

    private static void complete(EntityPlayer player, String key) {
        if (isComplete(player, key)) {
            return;
        }
        NBTTagCompound actions = player.getEntityData().getCompoundTag(ACTION_TAG);
        actions.setBoolean(key, true);
        player.getEntityData().setTag(ACTION_TAG, actions);
        try {
            Class<?> helper = Class.forName("thaumcraft.api.research.ResearchHelper");
            for (java.lang.reflect.Method method : helper.getMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if ("completeResearch".equals(method.getName())
                        && parameters.length == 2
                        && parameters[0].isAssignableFrom(player.getClass())
                        && parameters[1] == String.class) {
                    method.invoke(null, player, key);
                    return;
                }
            }
        } catch (Throwable ignored) {
            // The NBT marker remains authoritative if the helper is unavailable.
        }
    }
}
