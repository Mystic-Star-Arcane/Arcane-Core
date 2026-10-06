package com.arcanecore.compat.astralsorcery;

import hellfirepvp.astralsorcery.common.data.research.PlayerProgress;
import hellfirepvp.astralsorcery.common.data.research.ResearchProgression;
import hellfirepvp.astralsorcery.common.item.ItemKnowledgeShare;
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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import hellfirepvp.astralsorcery.common.data.research.ResearchManager;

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

    /**
     * Stores the sender's imported Thaumcraft entries and expands the native
     * Astral progression ids contained by the same scroll.  Native Astral
     * progress is passed directly from ItemKnowledgeShare.setKnowledge;
     * querying Thaumcraft alone would miss it because the two progress stores
     * are independent.
     */
    public static void capture(ItemStack stack, EntityPlayer player, PlayerProgress progress) {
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
        Map<String, NBTTagCompound> serializedEntries = new LinkedHashMap<String, NBTTagCompound>();

        // Native Astral progress is the authoritative source for the entries
        // mirrored from the Astral journal.  Mark those entries complete
        // directly; applying them later must not walk the Thaumcraft parent
        // graph and unlock CELESTIALSCANNING or any other unshared research.
        if (progress != null) {
            NBTTagCompound nativeProgress = new NBTTagCompound();
            progress.storeKnowledge(nativeProgress);
            addNativeEntries(serializedEntries,
                    nativeProgress.getIntArray("research"));
        }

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
                // Native Astral progress was added first and must not be
                // downgraded by an older/incomplete Thaumcraft mirror entry.
                if (!serializedEntries.containsKey(key)) {
                    serializedEntries.put(key, serialized);
                }
            }
        }
        NBTTagList entries = new NBTTagList();
        for (NBTTagCompound serialized : serializedEntries.values()) {
            entries.appendTag(serialized);
        }
        shared.setTag(RESEARCH_LIST_TAG, entries);
        persistent.setTag(SHARE_TAG, shared);

        // The native Astral item only serializes its own progression ids.
        // Include the corresponding ids for completed Arcane Core research so
        // the normal Astral merge path also works for a scroll inscribed from
        // Thaumcraft research.
        mergeNativeProgressionIntoKnowledgeTag(persistent,
                completedResearchKeys(serializedEntries.values()));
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
        // Creative full scrolls are handled by the HEAD injection below. The
        // original Astral method has already selected its force-maximize path;
        // there is no serialized knowledge to process in this branch.
        if (isCreativeKnowledgeShare(stack)) {
            return;
        }
        NBTTagCompound persistent = NBTHelper.getPersistentData(stack);
        NBTTagList entries = new NBTTagList();
        Set<String> serializedKeys = new java.util.HashSet<String>();
        if (persistent.hasKey(SHARE_TAG, Constants.NBT.TAG_COMPOUND)) {
            NBTTagCompound shared = persistent.getCompoundTag(SHARE_TAG);
            NBTTagList savedEntries = shared.getTagList(RESEARCH_LIST_TAG, Constants.NBT.TAG_COMPOUND);
            for (int index = 0; index < savedEntries.tagCount(); index++) {
                NBTTagCompound saved = savedEntries.getCompoundTagAt(index);
                String key = saved.getString(KEY_TAG);
                if (serializedKeys.add(key)) {
                    entries.appendTag(saved);
                }
            }
        }

        // Support scrolls written before the compatibility tag existed.  The
        // vanilla item always stores native Astral progress in knowledgeTag.
        // This also makes native and compatibility data additive rather than
        // replacing one another.
        if (persistent.hasKey("knowledgeTag", Constants.NBT.TAG_COMPOUND)) {
            NBTTagCompound nativeKnowledge = persistent.getCompoundTag("knowledgeTag");
            addNativeEntries(entries, serializedKeys,
                    nativeKnowledge.getIntArray("research"));
        }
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

        // Older scrolls may contain only arcane_core_astral_research and were
        // created before the reverse native mapping was added.  Apply their
        // corresponding Astral progression groups directly, without using
        // unsafeForceGiveResearch (which would recursively unlock parents).
        applyNativeProgressionFromEntries(entries, player);
    }

    /**
     * Unlocks the imported ASTRALSORCERY chapter without traversing the
     * imported parent/sibling graph.  The Arcane Core entries intentionally
     * mirror Astral Sorcery's journal, whose sibling links can point back to
     * a parent entry.  Thaumcraft's recursive grant routine therefore cannot
     * be used here: a creative full scroll would recurse forever on those
     * cycles.  A creative scroll is already an explicit full grant, so each
     * imported entry is completed directly and only the matching chapter is
     * touched.
     */
    public static void applyCreativeFullUnlock(ItemStack stack, EntityPlayer player) {
        if (!isServerPlayer(player) || stack == null || stack.isEmpty()
                || !isCreativeKnowledgeShare(stack) || !Loader.isModLoaded("thaumcraft")) {
            return;
        }
        AstralResearchCategoryRegistration.register();
        AstralResearchCategoryRegistration.repairExistingAstralResearch();
        int granted = 0;
        for (String key : AstralResearchCategoryRegistration
                .importedAstralResearchKeys()) {
            if (!isShareableAstralResearch(key)) {
                continue;
            }
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (entry == null) {
                continue;
            }
            if (grantResearchDirectly(player, key, entry)) {
                granted++;
            }
        }
        if (granted > 0 && player instanceof EntityPlayerMP) {
            ThaumcraftCapabilities.getKnowledge(player).sync((EntityPlayerMP) player);
        }
    }

    /**
     * Mirrors a completed Arcane Core Thaumcraft entry back into Astral
     * Sorcery's native progression.  This is used by both the normal
     * Thaumcraft completion path and the command compatibility path, so it
     * also covers external share books that call CommandThaumcraft directly.
     *
     * Only imported ASTRALSORCERY entries are accepted.  In particular,
     * CELESTIALSCANNING and other Thaumcraft prerequisites do not implicitly
     * grant the Astral chapter.
     */
    public static void syncNativeProgressionFromResearch(EntityPlayer player,
                                                          String researchKey) {
        if (!(player instanceof EntityPlayerMP) || !isServerPlayer(player)
                || researchKey == null || researchKey.trim().isEmpty()
                || !Loader.isModLoaded("astralsorcery")
                || !Loader.isModLoaded("thaumcraft")) {
            return;
        }

        String key = researchKey.trim();
        int at = key.indexOf('@');
        if (at >= 0) {
            key = key.substring(0, at);
        }
        if (!isShareableAstralResearch(key)) {
            return;
        }

        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null || !knowledge.isResearchComplete(key)) {
            return;
        }

        Set<String> completedKeys = new LinkedHashSet<String>();
        completedKeys.add(key);
        Set<Integer> progressionIds = AstralResearchCategoryRegistration
                .nativeProgressionIdsForImportedResearch(completedKeys);
        if (progressionIds.isEmpty()) {
            return;
        }

        // Avoid repeatedly saving/synchronizing the native capability when
        // Thaumcraft revisits an already-complete entry during recursive
        // grants or when a share book contains duplicate research ids.
        Set<Integer> missingIds = new LinkedHashSet<Integer>();
        PlayerProgress current = ResearchManager.getProgress(player,
                net.minecraftforge.fml.relauncher.Side.SERVER);
        for (Integer progressionId : progressionIds) {
            ResearchProgression progression = ResearchProgression.getById(progressionId);
            if (progression != null && (current == null
                    || !current.getResearchProgression().contains(progression))) {
                missingIds.add(progressionId);
            }
        }
        if (missingIds.isEmpty()) {
            return;
        }

        NBTTagCompound nativeKnowledge = new NBTTagCompound();
        int[] ids = new int[missingIds.size()];
        int index = 0;
        for (Integer progressionId : missingIds) {
            ids[index++] = progressionId;
        }
        nativeKnowledge.setIntArray("research", ids);
        PlayerProgress nativeProgress = new PlayerProgress();
        nativeProgress.loadKnowledge(nativeKnowledge);
        ResearchManager.mergeApplyPlayerprogress(nativeProgress, player);
    }

    /**
     * Completes one imported entry without invoking Thaumcraft's recursive
     * prerequisite walker.  This is deliberately the same stage/flag shape
     * used by normal share-scroll application below, but it never grants a
     * parent or sibling that is not itself part of the imported chapter.
     */
    private static boolean grantResearchDirectly(EntityPlayer player, String key,
                                                  ResearchEntry entry) {
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null || key == null || entry == null) {
            return false;
        }

        boolean changed = false;
        if (!knowledge.isResearchKnown(key) && knowledge.addResearch(key)) {
            changed = true;
        }

        int stageCount = entry.getStages() == null ? 0 : entry.getStages().length;
        if (stageCount <= 0) {
            stageCount = AstralResearchCategoryRegistration
                    .importedAstralResearchStageCount(key);
        }
        int completeStage = stageCount + 1;
        if (knowledge.getResearchStage(key) < completeStage
                && knowledge.setResearchStage(key, completeStage)) {
            changed = true;
        }
        if (knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH)) {
            changed = true;
        }
        if (markGranted(player, key)) {
            changed = true;
        }
        return changed;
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
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge != null && knowledge.isResearchComplete(key)) {
            // Thaumcraft knowledge is synchronized to the client, while the
            // private entity marker below is not guaranteed to be.  A complete
            // imported entry therefore remains visible after a reconnect.
            return true;
        }
        NBTTagCompound granted = player.getEntityData().getCompoundTag(GRANTED_TAG);
        return granted.getBoolean(key);
    }

    private static void addNativeEntries(Map<String, NBTTagCompound> target,
                                         int[] progressionIds) {
        for (String key : AstralResearchCategoryRegistration
                .importedAstralResearchForNativeProgression(progressionIds)) {
            NBTTagCompound serialized = new NBTTagCompound();
            serialized.setString(KEY_TAG, key);
            serialized.setInteger(STAGE_TAG,
                    AstralResearchCategoryRegistration.importedAstralResearchStageCount(key) + 1);
            serialized.setBoolean(COMPLETE_TAG, true);
            target.put(key, serialized);
        }
    }

    private static void addNativeEntries(NBTTagList target, Set<String> existingKeys,
                                         int[] progressionIds) {
        for (String key : AstralResearchCategoryRegistration
                .importedAstralResearchForNativeProgression(progressionIds)) {
            if (!existingKeys.add(key)) {
                continue;
            }
            NBTTagCompound serialized = new NBTTagCompound();
            serialized.setString(KEY_TAG, key);
            serialized.setInteger(STAGE_TAG,
                    AstralResearchCategoryRegistration.importedAstralResearchStageCount(key) + 1);
            serialized.setBoolean(COMPLETE_TAG, true);
            target.appendTag(serialized);
        }
    }

    private static boolean isCreativeKnowledgeShare(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getItem() instanceof ItemKnowledgeShare
                && ((ItemKnowledgeShare) stack.getItem()).isCreative(stack);
    }

    private static Set<String> completedResearchKeys(
            Iterable<NBTTagCompound> serializedEntries) {
        Set<String> result = new LinkedHashSet<String>();
        if (serializedEntries == null) {
            return result;
        }
        for (NBTTagCompound serialized : serializedEntries) {
            if (serialized == null) {
                continue;
            }
            String key = serialized.getString(KEY_TAG);
            if (isShareableAstralResearch(key) && isSerializedComplete(serialized, key)) {
                result.add(key);
            }
        }
        return result;
    }

    private static boolean isSerializedComplete(NBTTagCompound serialized, String key) {
        if (serialized.getBoolean(COMPLETE_TAG)) {
            return true;
        }
        if (serialized.hasKey(COMPLETE_TAG)) {
            return false;
        }
        int stageCount = AstralResearchCategoryRegistration
                .importedAstralResearchStageCount(key);
        return stageCount > 0 && serialized.getInteger(STAGE_TAG) > stageCount;
    }

    private static void mergeNativeProgressionIntoKnowledgeTag(
            NBTTagCompound persistent, Set<String> completedKeys) {
        if (persistent == null || completedKeys == null || completedKeys.isEmpty()
                || !persistent.hasKey("knowledgeTag", Constants.NBT.TAG_COMPOUND)) {
            return;
        }
        NBTTagCompound nativeKnowledge = persistent.getCompoundTag("knowledgeTag");
        Set<Integer> progressionIds = new LinkedHashSet<Integer>();
        for (int progressionId : nativeKnowledge.getIntArray("research")) {
            progressionIds.add(progressionId);
        }
        progressionIds.addAll(AstralResearchCategoryRegistration
                .nativeProgressionIdsForImportedResearch(completedKeys));
        int[] merged = new int[progressionIds.size()];
        int index = 0;
        for (Integer progressionId : progressionIds) {
            merged[index++] = progressionId;
        }
        nativeKnowledge.setIntArray("research", merged);
        persistent.setTag("knowledgeTag", nativeKnowledge);
    }

    private static void applyNativeProgressionFromEntries(NBTTagList entries,
                                                           EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP) || entries == null
                || entries.tagCount() == 0) {
            return;
        }
        List<NBTTagCompound> serializedEntries = new java.util.ArrayList<NBTTagCompound>();
        for (int index = 0; index < entries.tagCount(); index++) {
            serializedEntries.add(entries.getCompoundTagAt(index));
        }
        Set<String> completedKeys = completedResearchKeys(serializedEntries);
        Set<Integer> progressionIds = AstralResearchCategoryRegistration
                .nativeProgressionIdsForImportedResearch(completedKeys);
        if (progressionIds.isEmpty()) {
            return;
        }

        NBTTagCompound nativeKnowledge = new NBTTagCompound();
        int[] ids = new int[progressionIds.size()];
        int index = 0;
        for (Integer progressionId : progressionIds) {
            ids[index++] = progressionId;
        }
        nativeKnowledge.setIntArray("research", ids);
        PlayerProgress nativeProgress = new PlayerProgress();
        nativeProgress.loadKnowledge(nativeKnowledge);
        ResearchManager.mergeApplyPlayerprogress(nativeProgress, player);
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
