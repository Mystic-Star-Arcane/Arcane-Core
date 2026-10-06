package com.arcanecore.compat.astralsorcery;

import hellfirepvp.astralsorcery.common.util.nbt.NBTHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.Loader;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.capabilities.ThaumcraftCapabilities;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchEntry;

import java.util.Set;

/** Shares the Thaumcraft research entries imported into Astral Sorcery's chapter. */
public final class AstralKnowledgeShareCompat {
    private static final String SHARE_TAG = "arcane_core_astral_research";
    private static final String RESEARCH_LIST_TAG = "entries";
    private static final String KEY_TAG = "key";
    private static final String STAGE_TAG = "stage";

    private AstralKnowledgeShareCompat() {
    }

    /** Stores only the sender's entries from the Astral Sorcery Thaumcraft category. */
    public static void capture(ItemStack stack, EntityPlayer player) {
        if (!isServerPlayer(player) || stack == null || stack.isEmpty()
                || !Loader.isModLoaded("thaumcraft")) {
            return;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null) {
            return;
        }

        NBTTagCompound persistent = NBTHelper.getPersistentData(stack);
        NBTTagCompound shared = new NBTTagCompound();
        NBTTagList entries = new NBTTagList();
        Set<String> researchList = knowledge.getResearchList();
        if (researchList != null) {
            for (String key : researchList) {
                if (!isShareableAstralResearch(key)) {
                    continue;
                }
                ResearchEntry entry = ResearchCategories.getResearch(key);
                if (entry == null) {
                    continue;
                }
                NBTTagCompound serialized = new NBTTagCompound();
                serialized.setString(KEY_TAG, key);
                serialized.setInteger(STAGE_TAG, Math.max(0, knowledge.getResearchStage(key)));
                entries.appendTag(serialized);
            }
        }
        shared.setTag(RESEARCH_LIST_TAG, entries);
        persistent.setTag(SHARE_TAG, shared);
    }

    /**
     * Applies saved entries directly.  This deliberately does not call
     * ResearchManager.completeResearch(), because that method recursively
     * enforces parent research and would unlock unrelated prerequisites.
     */
    public static void apply(ItemStack stack, EntityPlayer player) {
        if (!isServerPlayer(player) || stack == null || stack.isEmpty()
                || !Loader.isModLoaded("thaumcraft")) {
            return;
        }
        NBTTagCompound persistent = NBTHelper.getPersistentData(stack);
        if (!persistent.hasKey(SHARE_TAG, Constants.NBT.TAG_COMPOUND)) {
            return;
        }
        NBTTagCompound shared = persistent.getCompoundTag(SHARE_TAG);
        NBTTagList entries = shared.getTagList(RESEARCH_LIST_TAG, Constants.NBT.TAG_COMPOUND);
        if (entries.tagCount() == 0) {
            return;
        }

        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null) {
            return;
        }
        boolean changed = false;
        for (int index = 0; index < entries.tagCount(); index++) {
            NBTTagCompound serialized = entries.getCompoundTagAt(index);
            String key = serialized.getString(KEY_TAG);
            if (!isShareableAstralResearch(key)) {
                continue;
            }
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (entry == null) {
                continue;
            }

            int previousStage = knowledge.getResearchStage(key);
            if (!knowledge.isResearchKnown(key)) {
                if (knowledge.addResearch(key)) {
                    changed = true;
                }
                previousStage = Math.max(previousStage, knowledge.getResearchStage(key));
            }

            int storedStage = Math.max(0, serialized.getInteger(STAGE_TAG));
            if (storedStage > previousStage && knowledge.setResearchStage(key, storedStage)) {
                changed = true;
            }
            if (knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH)) {
                changed = true;
            }
        }
        if (changed && player instanceof EntityPlayerMP) {
            knowledge.sync((EntityPlayerMP) player);
        }
    }

    private static boolean isShareableAstralResearch(String key) {
        if (key == null || key.isEmpty() || key.startsWith("ARCANECORE_ASTRAL_")) {
            return false;
        }
        ResearchEntry entry = ResearchCategories.getResearch(key);
        return entry != null
                && AstralResearchCategoryRegistration.CATEGORY.equals(entry.getCategory());
    }

    private static boolean isServerPlayer(EntityPlayer player) {
        return player != null && player.world != null && !player.world.isRemote;
    }
}
