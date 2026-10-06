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
    private static final String COMPLETE_TAG = "complete";
    private static final String GRANTED_TAG = "arcane_core_astral_share_granted";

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

        // Populate the static key cache before reading the capability. This is
        // deliberately safe to call during the registration/repair window.
        AstralResearchCategoryRegistration.importedAstralResearchKeys();
        AstralResearchCategoryRegistration.register();
        AstralResearchCategoryRegistration.repairExistingAstralResearch();

        NBTTagCompound persistent = NBTHelper.getPersistentData(stack);
        NBTTagCompound shared = new NBTTagCompound();
        NBTTagList entries = new NBTTagList();
        Set<String> researchList = knowledge.getResearchList();
        if (researchList != null) {
            for (String key : researchList) {
                if (!isShareableAstralResearch(key)) {
                    continue;
                }
                NBTTagCompound serialized = new NBTTagCompound();
                serialized.setString(KEY_TAG, key);
                serialized.setInteger(STAGE_TAG, Math.max(0, knowledge.getResearchStage(key)));
                serialized.setBoolean(COMPLETE_TAG, knowledge.isResearchComplete(key));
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
        AstralResearchCategoryRegistration.register();
        AstralResearchCategoryRegistration.repairExistingAstralResearch();
        boolean changed = false;
        for (int index = 0; index < entries.tagCount(); index++) {
            NBTTagCompound serialized = entries.getCompoundTagAt(index);
            String key = serialized.getString(KEY_TAG);
            if (!isShareableAstralResearch(key)) {
                continue;
            }
            ResearchEntry entry = ResearchCategories.getResearch(key);

            int previousStage = knowledge.getResearchStage(key);
            if (!knowledge.isResearchKnown(key)) {
                if (knowledge.addResearch(key)) {
                    changed = true;
                }
                previousStage = Math.max(previousStage, knowledge.getResearchStage(key));
            }

            int storedStage = Math.max(0, serialized.getInteger(STAGE_TAG));
            int stageCount = entry == null || entry.getStages() == null ? 0 : entry.getStages().length;
            if (stageCount <= 0) {
                stageCount = AstralResearchCategoryRegistration.importedAstralResearchStageCount(key);
            }
            // A scroll is a delivery mechanism, not a second prerequisite
            // graph. Every entry it contains must become available even when
            // its parent was not shared. Complete the imported entry directly
            // instead of routing through ResearchManager.completeResearch().
            // This also repairs old scrolls that only stored a stage value.
            boolean storedComplete = serialized.getBoolean(COMPLETE_TAG)
                    || (!serialized.hasKey(COMPLETE_TAG) && stageCount > 0
                    && storedStage > stageCount);
            int grantedStage = storedComplete
                    ? Math.max(storedStage, stageCount + 1)
                    : storedStage;
            if (grantedStage > previousStage && knowledge.setResearchStage(key, grantedStage)) {
                changed = true;
            }
            if (knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH)) {
                changed = true;
            }
            if (markGranted(player, key)) {
                changed = true;
            }
        }
        if (changed && player instanceof EntityPlayerMP) {
            knowledge.sync((EntityPlayerMP) player);
        }
    }

    public static boolean isShareableAstralResearch(String key) {
        if (key == null || key.isEmpty() || key.startsWith("ARCANECORE_ASTRAL_")) {
            return false;
        }
        if (AstralResearchCategoryRegistration.isImportedAstralResearchKey(key)) {
            return true;
        }
        try {
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (entry != null) {
                return AstralResearchCategoryRegistration.CATEGORY.equalsIgnoreCase(entry.getCategory());
            }
        } catch (Throwable ignored) {
            // Fall back to the immutable imported data below.
        }
        return AstralResearchCategoryRegistration.isImportedAstralResearchKey(key);
    }

    /** True only for entries that were directly delivered by a share scroll. */
    public static boolean wasGrantedByShare(EntityPlayer player, String key) {
        if (player == null || key == null || !isShareableAstralResearch(key)) {
            return false;
        }
        NBTTagCompound granted = player.getEntityData().getCompoundTag(GRANTED_TAG);
        return granted.getBoolean(key);
    }

    private static boolean markGranted(EntityPlayer player, String key) {
        if (player == null || key == null) {
            return false;
        }
        NBTTagCompound root = player.getEntityData();
        NBTTagCompound granted = root.getCompoundTag(GRANTED_TAG);
        if (granted.getBoolean(key)) {
            return false;
        }
        granted.setBoolean(key, true);
        root.setTag(GRANTED_TAG, granted);
        return true;
    }

    private static boolean isServerPlayer(EntityPlayer player) {
        return player != null && player.world != null && !player.world.isRemote;
    }
}
