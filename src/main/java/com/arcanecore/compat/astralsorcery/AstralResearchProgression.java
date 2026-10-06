package com.arcanecore.compat.astralsorcery;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.capabilities.ThaumcraftCapabilities;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchEntry;
import thaumcraft.api.research.ResearchStage;
import thaumcraft.common.lib.research.ResearchManager;

/** Server-side discovery and progression rules for the Astral Sorcery chapter. */
public final class AstralResearchProgression {
    private static final String SHRINES = "RESEARCHSHRINESNAME";
    private static final String CONSTELLATION_PAPER = "RESEARCHCPAPERNAME";
    private static final String MARBLE = "RESEARCHMARBLETYPESNAME";
    private static final String SOOTY_MARBLE = "RESEARCHSOOTYMARBLENAME";
    private static final String ORES = "RESEARCHORESNAME";
    private static final String WAND = "RESEARCHWANDNAME";
    private static final String ALTAR = "RESEARCHALTAR1NAME";

    private static final String DISCOVERY_FLAG = "arcane_core_astral_discovery_observed";
    private static final String SHRINES_FLAG = "arcane_core_astral_shrines";
    private static final String PAPER_FLAG = "arcane_core_astral_constellation_paper";
    private static final String MARBLE_FLAG = "arcane_core_astral_marble";
    private static final String ORE_FLAG = "arcane_core_astral_ore";
    private static final String SAND_ORE_FLAG = "arcane_core_astral_sand_ore";
    private static final String STAR_METAL_FLAG = "arcane_core_astral_star_metal";
    private static final String WAND_FLAG = "arcane_core_astral_wand";
    private static final String ALTAR_FLAG = "arcane_core_astral_altar";

    private AstralResearchProgression() {
    }

    public static boolean isAstralResearch(ResearchEntry entry) {
        return entry != null
                && (AstralResearchCategoryRegistration.CATEGORY.equalsIgnoreCase(entry.getCategory())
                || AstralResearchCategoryRegistration.isImportedAstralResearchKey(entry.getKey()));
    }

    public static boolean canOpen(EntityPlayer player, ResearchEntry entry) {
        if (entry == null) return false;
        if (!isAstralResearch(entry)) return true;
        if (isAuxiliaryRequirement(entry.getKey())) return false;
        if (player == null) return false;
        if (AstralKnowledgeShareCompat.wasGrantedByShare(player, entry.getKey())) {
            return true;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge.isResearchComplete(entry.getKey())) {
            return true;
        }
        return hasUnlockedParentResearch(player, entry.getKey());
    }

    public static boolean shouldRenderIcon(EntityPlayer player, ResearchEntry entry) {
        if (entry == null) return false;
        if (!isAstralResearch(entry)) return true;
        if (isAuxiliaryRequirement(entry.getKey())) return false;
        if (player == null) return false;
        if (AstralKnowledgeShareCompat.wasGrantedByShare(player, entry.getKey())) {
            return true;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge.isResearchComplete(entry.getKey())) {
            return true;
        }
        return hasUnlockedParentResearch(player, entry.getKey());
    }

    private static boolean isAuxiliaryRequirement(String key) {
    if (key != null && key.startsWith("ARCANECORE_ASTRAL_")) {
        return true;
    }
        return key != null
                && (key.startsWith("ARCANECORE_ASTRAL_SCAN_")
                || key.startsWith("ARCANECORE_ASTRAL_CRAFT_")
                || key.startsWith("ARCANECORE_ASTRAL_INVENTORY_"));
    }

    public static void onPlayerTick(EntityPlayer player) {
        if (player == null || player.world == null || player.world.isRemote
                || !Loader.isModLoaded("astralsorcery") || player.ticksExisted % 20 != 0) {
            return;
        }
        if (ResearchCategories.getResearchCategory(AstralResearchCategoryRegistration.CATEGORY) == null) {
            return;
        }

        // Research registration is completed during mod initialization. Do
        // not mutate ResearchCategories while the browser is rendering.
        AstralResearchCraftProgression.updateInventoryRequirements(player);
        normalizeBinaryDiscovery(player);
        completeScanRequirementsFromFlags(player);

        // Discovery is intentionally completed by the research click handler.
        // Its only prerequisite is CELESTIALSCANNING.

        if (!hasFlag(player, SHRINES_FLAG)
                && hasParentRequisites(player, SHRINES)
                && isNearAncientShrine(player)) {
            setFlag(player, SHRINES_FLAG);
            completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_SHRINE_KEY);
        }

        if (hasFlag(player, SHRINES_FLAG)) {
            tryComplete(player, SHRINES);
        }
        if (hasFlag(player, PAPER_FLAG)) {
            tryComplete(player, CONSTELLATION_PAPER);
        }
        if (hasFlag(player, MARBLE_FLAG)) {
            tryComplete(player, MARBLE);
        }
        if (hasFlag(player, ORE_FLAG) && hasFlag(player, SAND_ORE_FLAG)) {
            tryComplete(player, ORES);
        }
        if (hasFlag(player, WAND_FLAG)) {
            tryComplete(player, WAND);
        }
        if (hasFlag(player, ALTAR_FLAG)) {
            tryComplete(player, ALTAR);
        }
        completeConfiguredActionResearch(player);
            completeRadianceIfReady(player);
}

    public static void observeThaumometer(EntityPlayer player, ItemStack scanner, BlockPos target) {
        if (player == null || !isScannerHeld(player)) {
            return;
        }
        if (target != null) {
            ResourceLocation block = player.world.getBlockState(target).getBlock().getRegistryName();
            if (isBlock(block, "astralsorcery", "blockmarble")) {
                setFlag(player, MARBLE_FLAG);
                completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_MARBLE_KEY);
            }
            if (isBlock(block, "astralsorcery", "blockcustomore")) {
                setFlag(player, ORE_FLAG);
                completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_ORE_KEY);
            }
            if (isBlock(block, "astralsorcery", "blockcustomsandore")) {
                setFlag(player, SAND_ORE_FLAG);
                completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_SAND_ORE_KEY);
            }
        }
    }

    public static void observeCraft(EntityPlayer player, ItemStack crafted) {
        if (player == null || crafted == null || crafted.isEmpty()) {
            return;
        }
        ResourceLocation id = crafted.getItem().getRegistryName();
        if (isItem(id, "astralsorcery", "itemwand")) {
            setFlag(player, WAND_FLAG);
            completeActionResearch(player, WAND);
            String augmentResearch = AstralResearchGate.wandAugmentResearchKey(crafted);
            if (augmentResearch != null) {
                setFlag(player, wandActionFlag(augmentResearch));
                completeActionResearch(player, augmentResearch);
            }
            completeScanRequirement(player, AstralResearchCategoryRegistration.CRAFT_WAND_KEY);
        }
        if (isItem(id, "astralsorcery", "blockaltar") && crafted.getMetadata() == 0) {
            setFlag(player, ALTAR_FLAG);
            completeActionResearch(player, ALTAR);
            completeScanRequirement(player, AstralResearchCategoryRegistration.CRAFT_ALTAR_KEY);
        }
        // This also handles Astral altar output. The NBT-aware resolver in
        // AstralResearchGate completes only the matching constellation wand
        // research; a plain itemwand cannot complete an attunement entry.
        AstralResearchGate.unlockForStack(player, crafted);
    }

    public static void observeScannerUse(EntityPlayer player, ItemStack scanner) {
        if (player == null || !isScannerHeld(player)) {
            return;
        }

        // RightClickItem may report either hand. The constellation paper may be
        // in the opposite hand from the Thaumometer/Looking Glass.
        ItemStack mainhand = player.getHeldItemMainhand();
        ItemStack offhand = player.getHeldItemOffhand();
        ItemStack target = isConstellationPaper(scanner)
                ? scanner
                : (isConstellationPaper(mainhand)
                ? mainhand
                : (isConstellationPaper(offhand) ? offhand : ItemStack.EMPTY));
        if (!isConstellationPaper(target)) {
            return;
        }

        setFlag(player, PAPER_FLAG);
        completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_PAPER_KEY);
    }

    /** Called after Thaumcraft accepts an actual scan target. */
    public static void observeScannedObject(EntityPlayer player, Object object) {
        if (player == null || player.world == null || player.world.isRemote
                || !isScannerHeld(player) || object == null) {
            return;
        }

        if (object instanceof net.minecraft.util.math.BlockPos) {
            net.minecraft.util.math.BlockPos target =
                    (net.minecraft.util.math.BlockPos) object;
            ResourceLocation block = player.world.getBlockState(target).getBlock().getRegistryName();
            if (isBlock(block, "astralsorcery", "blockmarble")) {
                setFlag(player, MARBLE_FLAG);
                completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_MARBLE_KEY);
            }
            if (isBlock(block, "astralsorcery", "blockcustomore")) {
                setFlag(player, ORE_FLAG);
                completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_ORE_KEY);
            }
            if (isBlock(block, "astralsorcery", "blockcustomsandore")) {
                setFlag(player, SAND_ORE_FLAG);
                completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_SAND_ORE_KEY);
            }
            return;
        }

        ItemStack scanned = ItemStack.EMPTY;
        if (object instanceof net.minecraft.entity.item.EntityItem) {
            scanned = ((net.minecraft.entity.item.EntityItem) object).getItem();
        } else if (object instanceof ItemStack) {
            scanned = (ItemStack) object;
        } else if (object instanceof net.minecraft.item.Item) {
            scanned = new ItemStack((net.minecraft.item.Item) object, 1, 0);
        }
        if (isConstellationPaper(scanned)) {
            setFlag(player, PAPER_FLAG);
            completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_PAPER_KEY);
        }
        if (isStarMetal(scanned)) {
            setFlag(player, STAR_METAL_FLAG);
            completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY);
        }
    }

    private static void observeScannedBlock(EntityPlayer player, BlockPos target) {
        if (player.world == null || target == null) {
            return;
        }
        ResourceLocation block = player.world.getBlockState(target).getBlock().getRegistryName();
        if (isBlock(block, "astralsorcery", "blockmarble")) {
            setFlag(player, MARBLE_FLAG);
            completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_MARBLE_KEY);
        }
        if (isBlock(block, "astralsorcery", "blockcustomore")) {
            setFlag(player, ORE_FLAG);
            completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_ORE_KEY);
        }
        if (isBlock(block, "astralsorcery", "blockcustomsandore")) {
            setFlag(player, SAND_ORE_FLAG);
            completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_SAND_ORE_KEY);
        }
    }

    /**
     * Matches Thaumic Augmentation's base research: once the prerequisite is
     * known, mark this text-bearing entry as fully researched immediately.
     */
    private static void normalizeBinaryDiscovery(EntityPlayer player) {
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        String key = AstralResearchCategoryRegistration.DISCOVERY_KEY;
        if (knowledge.isResearchComplete(key)) {
            return;
        }
        int stage = knowledge.getResearchStage(key);
        if (stage >= 2) {
            completeResearchDirect(player, key);
        } else if (stage == 1) {
            knowledge.setResearchStage(key, 0);
            syncKnowledge(player);
        }
    }

    public static boolean canUnlockDiscovery(EntityPlayer player) {
        return player != null && player.world != null && !player.world.isRemote
                && hasUnlockedParentResearch(player, AstralResearchCategoryRegistration.DISCOVERY_KEY);
    }

    public static void unlockDiscovery(EntityPlayer player) {
        completeResearchDirect(player, AstralResearchCategoryRegistration.DISCOVERY_KEY);
    }

    private static void tryComplete(EntityPlayer player, String key) {
        if (player == null || player.world == null || player.world.isRemote || key == null) {
            return;
        }
        // The iron-transmutation prerequisite may make the Star Metal entry
        // available, but it must never complete either the visible research
        // or its hidden scan marker. Only the real Thaumcraft scan callback
        // sets STAR_METAL_FLAG.
        if ((AstralResearchCategoryRegistration.STAR_METAL_RESEARCH_KEY.equals(key)
                || AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY.equals(key))
                && !hasFlag(player, STAR_METAL_FLAG)) {
            return;
        }
        // The action may be observed before the prerequisite research is
        // unlocked. Keep the action flag, but delay the visible research.
        if (!hasUnlockedParentResearch(player, key)) {
            return;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        ResearchEntry entry = ResearchCategories.getResearch(key);
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        int completedStage = entry != null && entry.getStages() != null
                ? entry.getStages().length + 1 : 3;
        knowledge.setResearchStage(key, completedStage);
        syncKnowledge(player);
    }

    public static boolean isAstralResearchKey(String key) {
        return AstralResearchCategoryRegistration.isAstralResearchKey(key);
    }

    public static boolean isActionResearch(String key) {
        if (key == null) {
            return false;
        }
        // These are the visible research entries whose completion is tied to
        // an actual in-world action rather than opening the research page.
        if ("RESEARCHSHRINESNAME".equals(key)
                || "RESEARCHCPAPERNAME".equals(key)
                || "RESEARCHMARBLETYPESNAME".equals(key)
                || "RESEARCHORESNAME".equals(key)
                || "RESEARCHWANDNAME".equals(key)
                || "RESEARCHALTAR1NAME".equals(key)) {
            return true;
        }
        // Each attuned wand research is completed only by crafting the wand
        // carrying that research's exact AugmentName NBT.
        if (AstralResearchGate.isWandAugmentResearchKey(key)) {
            return true;
        }

        // ARCANECORE_ASTRAL_* entries are internal requirement markers. They
        // are completed by the scan/craft observers and must remain usable by
        // AstralResearchCraftProgression's marker updates.
        if (key.startsWith("ARCANECORE_ASTRAL_")) {
            return false;
        }

        // Imported Astral entries can have a craft/scan requirement without
        // being one of the fixed legacy keys above. Protect those visible
        // entries from Thaumcraft's generic page-click completion as well.
        try {
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (!isAstralResearch(entry) || entry.getStages() == null) {
                return false;
            }
            for (ResearchStage stage : entry.getStages()) {
                if (stage == null || stage.getResearch() == null) {
                    continue;
                }
                for (String requirement : stage.getResearch()) {
                    if (requirement != null && requirement.startsWith("ARCANECORE_ASTRAL_")) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // Research registration may not be ready during early startup.
        }
        return false;
    }

    public static boolean beginResearch(EntityPlayer player, String key) {
        if (player == null || player.world == null || player.world.isRemote || key == null
                || isResearchComplete(player, key) || !hasUnlockedParentResearch(player, key)) {
            return false;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        // A started entry must not report progress forever: native
        // completeResearch repeatedly calls progressResearch until false.
        if (knowledge.getResearchStage(key) >= 1) {
            return false;
        }
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        if (knowledge.getResearchStage(key) < 1) {
            knowledge.setResearchStage(key, 1);
        }
        syncKnowledge(player);
        return true;
    }

    public static boolean hasActionCompleted(EntityPlayer player, String key) {
        if (player == null || key == null) {
            return false;
        }
        if ("RESEARCHSHRINESNAME".equals(key)) {
            return hasFlag(player, SHRINES_FLAG);
        }
        if ("RESEARCHCPAPERNAME".equals(key)) {
            return hasFlag(player, PAPER_FLAG);
        }
        if ("RESEARCHMARBLETYPESNAME".equals(key)) {
            return hasFlag(player, MARBLE_FLAG);
        }
        if ("RESEARCHORESNAME".equals(key)) {
            return hasFlag(player, ORE_FLAG)
                    && hasFlag(player, SAND_ORE_FLAG);
        }
        if ("RESEARCHWANDNAME".equals(key)) {
            return hasFlag(player, WAND_FLAG);
        }
        if ("RESEARCHALTAR1NAME".equals(key)) {
            return hasFlag(player, ALTAR_FLAG);
        }
        if (AstralResearchCategoryRegistration.STAR_METAL_RESEARCH_KEY.equals(key)) {
            // The Star Metal research is completed only by the native scan
            // callback. Do not let the generic marker/research check infer
            // completion merely because its iron-transmutation parent is known.
            return hasFlag(player, STAR_METAL_FLAG);
        }
        if (AstralResearchGate.isWandAugmentResearchKey(key)) {
            return hasFlag(player, wandActionFlag(key));
        }
        return hasDynamicActionRequirement(player, key);
    }

    /** True only after the Star Metal ingot was observed by Thaumcraft's scanner. */
    public static boolean hasStarMetalScan(EntityPlayer player) {
        return hasFlag(player, STAR_METAL_FLAG);
    }

    private static boolean hasDynamicActionRequirement(EntityPlayer player, String key) {
        try {
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (entry == null || entry.getStages() == null) {
                return false;
            }
            boolean hasMarker = false;
            for (ResearchStage stage : entry.getStages()) {
                if (stage == null || stage.getResearch() == null) {
                    continue;
                }
                for (String requirement : stage.getResearch()) {
                    if (requirement != null
                            && requirement.startsWith("ARCANECORE_ASTRAL_")) {
                        hasMarker = true;
                        break;
                    }
                }
                if (hasMarker) {
                    break;
                }
            }
            return hasMarker
                    && AstralResearchCraftProgression.areRequirementsComplete(player, entry);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void completeConfiguredActionResearch(EntityPlayer player) {
        thaumcraft.api.research.ResearchCategory category =
                ResearchCategories.getResearchCategory(AstralResearchCategoryRegistration.CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        for (ResearchEntry entry : category.research.values()) {
            if (entry == null || !isActionResearch(entry.getKey())) {
                continue;
            }
            completeActionResearch(player, entry.getKey());
        }
    }

    public static boolean completeActionResearch(EntityPlayer player, String key) {
        if (!isActionResearch(key) || !hasActionCompleted(player, key)
                || !hasUnlockedParentResearch(player, key)) {
            return false;
        }
        completeResearchDirect(player, key);
        if ("RESEARCHMARBLETYPESNAME".equals(key)) {
            makeResearchAvailable(player, SOOTY_MARBLE);
        }
        return true;
    }

    public static void completeResearchForGate(EntityPlayer player, String key) {
        completeResearchDirect(player, key);
    }

    private static void completeResearchDirect(EntityPlayer player, String key) {
        if (player == null || player.world == null || player.world.isRemote || key == null) {
            return;
        }
        if ((AstralResearchCategoryRegistration.STAR_METAL_RESEARCH_KEY.equals(key)
                || AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY.equals(key))
                && !hasFlag(player, STAR_METAL_FLAG)) {
            return;
        }
        // Iron-transmutation only unlocks the Star Metal research as a
        // prerequisite. Neither the visible research nor its hidden scan
        // marker may be completed until the Star Metal item was actually
        // scanned through Thaumcraft's scanning callback.
        // A completed task must not bypass an unfinished prerequisite. Keep
        // the task marker and retry it after the prerequisite is completed.
        if (isAstralResearchKey(key) && !hasUnlockedParentResearch(player, key)) {
            return;
        }
        // Completing a task is not enough when its visible research is still
        // behind an unfinished prerequisite. The task flag remains stored and
        // will be retried after the prerequisite is unlocked.
        if (isActionResearch(key)
                && (!hasUnlockedParentResearch(player, key) || !hasActionCompleted(player, key))) {
            return;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge.isResearchComplete(key)) {
            return;
        }
        ResearchEntry entry = ResearchCategories.getResearch(key);
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        int completedStage = entry != null && entry.getStages() != null
                ? entry.getStages().length + 1 : 3;
        knowledge.setResearchStage(key, completedStage);
        syncKnowledge(player);
    }

    private static void makeResearchAvailable(EntityPlayer player, String key) {
        if (player == null || player.world == null || player.world.isRemote || key == null
                || isResearchComplete(player, key)) {
            return;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        if (knowledge.getResearchStage(key) < 1) {
            knowledge.setResearchStage(key, 1);
        }
        syncKnowledge(player);
    }

    private static void syncKnowledge(EntityPlayer player) {
        if (player instanceof EntityPlayerMP) {
            ThaumcraftCapabilities.getKnowledge(player).sync((EntityPlayerMP) player);
        }
    }

    private static boolean hasUnlockedParentResearch(EntityPlayer player, String key) {
        try {
            if (player == null || key == null) {
                return false;
            }
            ResearchEntry entry = ResearchCategories.getResearch(key);
            Set<String> parents = new LinkedHashSet<>();
            if (entry != null && entry.getParents() != null) {
                java.util.Collections.addAll(parents, entry.getParents());
            }
            try {
                parents.addAll(AstralResearchGate.researchParents(key));
            } catch (Throwable ignored) {
                // ResearchGate is optional during early registration.
            }
            if (parents.isEmpty()) {
                return true;
            }
            IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
            for (String rawParent : parents) {
                String parent = normalizeResearchKey(rawParent);
                if (parent.isEmpty()) {
                    continue;
                }
                if (parent.charAt(0) == '!') {
                    if (knowledge.isResearchComplete(parent.substring(1))) {
                        return false;
                    }
                    continue;
                }
                // A prerequisite is unlocked only after its own research is
                // complete. This prevents a completed task from bypassing the
                // research tree merely because the child page was visible.
                if (!hasCompletedResearch(player, parent)) {
                    return false;
                }
            }
            return true;

        } catch (java.util.ConcurrentModificationException ignored) {
            return false;
        }
    }

    public static boolean isResearchActuallyComplete(EntityPlayer player, String key) {
        return hasCompletedResearch(player, key);
    }

    private static boolean hasCompletedResearch(EntityPlayer player, String key) {
        if (player == null || key == null || key.isEmpty()) {
            return false;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null) {
            return false;
        }
        if (knowledge.isResearchComplete(key)) {
            return true;
        }
        String normalized = normalizeResearchKey(key);
        return !normalized.equals(key) && knowledge.isResearchComplete(normalized);
    }

    private static boolean hasParentRequisites(EntityPlayer player, String key) {
        if (player == null || key == null) {
            return false;
        }
        ResearchEntry entry = ResearchCategories.getResearch(key);
        if (entry == null || entry.getParents() == null) {
            return true;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        for (String rawParent : entry.getParents()) {
            String parent = normalizeResearchKey(rawParent);
            if (parent.isEmpty()) {
                continue;
            }
            if (parent.charAt(0) == '!') {
                if (knowledge.isResearchComplete(parent.substring(1))) {
                    return false;
                }
            } else if (!isResearchAvailable(player, parent)) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeResearchKey(String rawKey) {
        if (rawKey == null) {
            return "";
        }
        String key = rawKey.trim();
        if (key.startsWith("~")) {
            key = key.substring(1);
        }
        if (key.startsWith("research.")) {
            key = key.substring("research.".length());
        }
        if (key.endsWith(".name")) {
            key = key.substring(0, key.length() - ".name".length());
        }
        int separator = key.indexOf('@');
        if (separator >= 0) {
            key = key.substring(0, separator);
        }
        return key;
    }

    public static boolean isResearchComplete(EntityPlayer player, String key) {
        return ThaumcraftCapabilities.getKnowledge(player).isResearchComplete(key);
    }

    /** A Thaumcraft parent is available once it is known; completion also counts. */
    public static boolean isResearchUnlocked(EntityPlayer player, String key) {
        if (player == null || key == null || key.isEmpty()) {
            return false;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null) {
            return false;
        }
        if (hasResearchState(knowledge, key)) {
            return true;
        }
        String normalized = normalizeResearchKey(key);
        return !normalized.equals(key) && hasResearchState(knowledge, normalized);
    }

    private static boolean hasResearchState(IPlayerKnowledge knowledge, String key) {
        if (knowledge.isResearchKnown(key)
                || knowledge.isResearchComplete(key)
                || knowledge.getResearchStage(key) > 0) {
            return true;
        }
        try {
            IPlayerKnowledge.EnumResearchStatus status = knowledge.getResearchStatus(key);
            if (status != null) {
                String name = status.name().toUpperCase(java.util.Locale.ROOT);
                return !name.contains("UNKNOWN") && !name.contains("NONE")
                        && !name.contains("UNRESEARCHED");
            }
        } catch (Throwable ignored) {
            // Older knowledge implementations may not expose a useful status.
        }
        return false;
    }

    /**
     * A content prerequisite is available once the parent is known/completed
     * or the parent research has become openable in the Thaumcraft handbook.
     * The latter is important for this mod's research flow: an entry can be
     * unlocked by its parent before the player has opened the entry itself.
     */
    public static boolean isResearchAvailable(EntityPlayer player, String key) {
        if (player == null || key == null || key.isEmpty()) {
            return false;
        }
        return isResearchAvailable(player, key, new java.util.HashSet<String>());
    }

    /**
     * Checks the research tree recursively. A parent is available when it is
     * known, completed, or has itself become available through its parents;
     * it does not need to be fully completed before the child recipe opens.
     */
    private static boolean isResearchAvailable(EntityPlayer player, String key,
                                               java.util.Set<String> visiting) {
        String normalized = normalizeResearchKey(key);
        if (normalized.isEmpty() || !visiting.add(normalized)) {
            return !normalized.isEmpty();
        }
        if (isResearchUnlocked(player, normalized)) {
            return true;
        }

        ResearchEntry entry = ResearchCategories.getResearch(normalized);
        if (entry == null && !normalized.equals(key)) {
            entry = ResearchCategories.getResearch(key);
        }
        if (entry == null) {
            return false;
        }
        // Non-Astral research must still be present in the player's knowledge;
        // this prevents the bridge from bypassing Thaumcraft's base research.
        if (!isAstralResearch(entry)) {
            return false;
        }

        String[] parents = entry.getParents();
        if (parents == null || parents.length == 0) {
            return true;
        }
        for (String rawParent : parents) {
            String parent = normalizeResearchKey(rawParent);
            if (parent.isEmpty()) {
                continue;
            }
            if (parent.charAt(0) == '!') {
                String blocked = normalizeResearchKey(parent.substring(1));
                if (isResearchUnlocked(player, blocked)) {
                    return false;
                }
            } else if (!isResearchAvailable(player, parent, visiting)) {
                return false;
            }
        }
        return true;
    }

    public static boolean isObservingNightSky(EntityPlayer player) {
        long time = player.world.getWorldTime() % 24000L;
        return time >= 13000L && time <= 23000L
                && player.rotationPitch <= -25.0F
                && player.world.canSeeSky(player.getPosition().up());
    }

    private static boolean isScannerHeld(EntityPlayer player) {
        return player != null && (isScanner(player.getHeldItemMainhand())
                || isScanner(player.getHeldItemOffhand()));
    }

    private static boolean isScanner(ItemStack stack) {
        ResourceLocation id = stack == null || stack.isEmpty() ? null : stack.getItem().getRegistryName();
        if (id == null) {
            return false;
        }
        String path = id.getResourcePath().toLowerCase();
        return path.contains("thaumometer") || path.contains("lookingglass")
                || path.contains("handtelescope") || path.contains("telescope")
                || path.contains("lens");
    }

    private static boolean isConstellationPaper(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem().getRegistryName() != null
                && "astralsorcery".equals(stack.getItem().getRegistryName().getResourceDomain())
                && "itemconstellationpaper".equals(stack.getItem().getRegistryName().getResourcePath())) {
            return true;
        }
        return arcaneCore$isConstellationPaper(stack);
    }

    private static boolean isBlock(ResourceLocation id, String namespace, String path) {
        return id != null && namespace.equals(id.getResourceDomain()) && path.equals(id.getResourcePath());
    }

    private static boolean isItem(ResourceLocation id, String namespace, String path) {
        return isBlock(id, namespace, path);
    }

    private static boolean hasItem(EntityPlayer player, String namespace, String path, int metadata) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (matches(stack, namespace, path, metadata)) return true;
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            if (matches(stack, namespace, path, metadata)) return true;
        }
        for (ItemStack stack : player.inventory.armorInventory) {
            if (matches(stack, namespace, path, metadata)) return true;
        }
        return false;
    }

    private static boolean matches(ItemStack stack, String namespace, String path, int metadata) {
        if (stack == null || stack.isEmpty() || !isItem(stack.getItem().getRegistryName(), namespace, path)) {
            return false;
        }
        return metadata < 0 || stack.getMetadata() == metadata;
    }

    private static void completeScanRequirementsFromFlags(EntityPlayer player) {
        if (hasFlag(player, SHRINES_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_SHRINE_KEY);
        if (hasFlag(player, PAPER_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_PAPER_KEY);
        if (hasFlag(player, MARBLE_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_MARBLE_KEY);
        if (hasFlag(player, ORE_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_ORE_KEY);
        if (hasFlag(player, SAND_ORE_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_SAND_ORE_KEY);
        if (hasFlag(player, STAR_METAL_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY);
        if (hasFlag(player, WAND_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.CRAFT_WAND_KEY);
        if (hasFlag(player, ALTAR_FLAG)) completeScanRequirement(player, AstralResearchCategoryRegistration.CRAFT_ALTAR_KEY);
    }

    private static void completeScanRequirement(EntityPlayer player, String key) {
        if (player == null || player.world == null || player.world.isRemote || key == null) {
            return;
        }
        if (AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY.equals(key)
                && !hasFlag(player, STAR_METAL_FLAG)) {
            return;
        }
        if (!ThaumcraftCapabilities.getKnowledge(player).isResearchComplete(key)) {
            completeResearchDirect(player, key);
        }
    }

    private static boolean isStarMetal(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ItemStack target = AstralResearchCategoryRegistration.craftRequirementIcon(
                AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY);
        return target != null && !target.isEmpty()
                && thaumcraft.api.ThaumcraftInvHelper.areItemStacksEqualForCrafting(stack, target);
    }

    private static boolean hasFlag(EntityPlayer player, String key) {
        return player.getEntityData().getBoolean(key);
    }

    private static void setFlag(EntityPlayer player, String key) {
        player.getEntityData().setBoolean(key, true);
    }

    private static String wandActionFlag(String key) {
        return "arcane_core_astral_wand_action_" + key;
    }

    /**
     * Checks Astral Sorcery's generated-structure cache when available. The
     * fallback recognizes the marble/collector-crystal footprint and keeps this
     * compatibility independent of Astral Sorcery's private implementation.
     */
    private static boolean isNearAncientShrine(EntityPlayer player) {
        if (isNearRecordedMountainStructure(player.world, player.getPosition())) {
            return true;
        }
        int marble = 0;
        int blackMarble = 0;
        int collector = 0;
        BlockPos center = player.getPosition();
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                for (int y = -8; y <= 8; y++) {
                    ResourceLocation id = player.world.getBlockState(center.add(x, y, z)).getBlock().getRegistryName();
                    if (isBlock(id, "astralsorcery", "blockmarble")) marble++;
                    if (isBlock(id, "astralsorcery", "blockblackmarble")) blackMarble++;
                    if (isBlock(id, "astralsorcery", "blockcollectorcrystal")) collector++;
                }
            }
        }
        return collector > 0 && marble + blackMarble >= 16;
    }

    private static boolean isNearRecordedMountainStructure(World world, BlockPos playerPos) {
        try {
            Class<?> manager = Class.forName("hellfirepvp.astralsorcery.common.data.world.WorldCacheManager");
            Class<?> saveKey = Class.forName("hellfirepvp.astralsorcery.common.data.world.WorldCacheManager$SaveKey");
            Object buffer = null;
            for (Method method : manager.getDeclaredMethods()) {
                if (!Modifier.isStatic(method.getModifiers()) || !"getOrLoadData".equals(method.getName())
                        || method.getParameterTypes().length != 2
                        || !method.getParameterTypes()[1].isAssignableFrom(saveKey)) {
                    continue;
                }
                for (Object key : saveKey.getEnumConstants()) {
                    if (!String.valueOf(key).toUpperCase().contains("STRUCTURE")) continue;
                    try {
                        method.setAccessible(true);
                        Object value = method.invoke(null, world, key);
                        if (value != null && value.getClass().getName().contains("StructureGenBuffer")) {
                            buffer = value;
                            break;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                if (buffer != null) break;
            }
            if (buffer == null) return false;
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
            return containsMountainPosition(buffer, playerPos, 0, false, seen);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean containsMountainPosition(Object value, BlockPos playerPos, int depth,
                                                     boolean mountain, Set<Object> seen) {
        if (value == null || depth > 6 || value instanceof String || value instanceof Number
                || value instanceof Boolean || value instanceof Character || seen.contains(value)) {
            return false;
        }
        if (value instanceof BlockPos) {
            BlockPos pos = (BlockPos) value;
            double dx = pos.getX() - playerPos.getX();
            double dy = pos.getY() - playerPos.getY();
            double dz = pos.getZ() - playerPos.getZ();
            return mountain && dx * dx + dy * dy + dz * dz <= 32.0D * 32.0D;
        }
        seen.add(value);
        if (value instanceof Map) {
            for (Object object : ((Map<?, ?>) value).entrySet()) {
                Map.Entry<?, ?> entry = (Map.Entry<?, ?>) object;
                boolean tagged = mountain || ancientStructureLabel(entry.getKey()) || ancientStructureLabel(entry.getValue());
                if (containsMountainPosition(entry.getKey(), playerPos, depth + 1, tagged, seen)
                        || containsMountainPosition(entry.getValue(), playerPos, depth + 1, tagged, seen)) return true;
            }
            return false;
        }
        if (value instanceof Collection) {
            for (Object object : (Collection<?>) value) {
                if (containsMountainPosition(object, playerPos, depth + 1, mountain, seen)) return true;
            }
            return false;
        }
        Class<?> type = value.getClass();
        if (type.isArray()) {
            int length = java.lang.reflect.Array.getLength(value);
            for (int index = 0; index < length; index++) {
                if (containsMountainPosition(java.lang.reflect.Array.get(value, index), playerPos, depth + 1, mountain, seen)) return true;
            }
            return false;
        }
        boolean tagged = mountain || ancientStructureLabel(value);
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
            try {
                field.setAccessible(true);
                if (containsMountainPosition(field.get(value), playerPos, depth + 1, tagged, seen)) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static boolean ancientStructureLabel(Object value) {
        if (value == null) return false;
        String label = String.valueOf(value).toUpperCase();
        return label.contains("MOUNTAIN") || label.contains("ANCIENT");
    }

    private static boolean arcaneCore$isConstellationPaper(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem() == null) {
            return false;
        }
        net.minecraft.item.Item item = stack.getItem();
        net.minecraft.item.Item registered = net.minecraft.item.Item.getByNameOrId(
                "astralsorcery:itemconstellationpaper");
        if (registered != null && item == registered) {
            return true;
        }
        ResourceLocation id = item.getRegistryName();
        String registryName = id == null ? "" : id.toString().toLowerCase();
        String unlocalized = item.getUnlocalizedName();
        String className = item.getClass().getName().toLowerCase();
        return (unlocalized != null
                && unlocalized.toLowerCase().replace("_", "")
                        .contains("constellationpaper"))
                || (registryName.contains("constellation") && registryName.contains("paper"))
                || className.contains("constellationpaper");
    }


    public static void completeRadianceIfReady(EntityPlayer player) {
        if (player == null || player.world == null || player.world.isRemote) {
            return;
        }
        String altarKey = AstralResearchCategoryRegistration.COLORED_ALTAR_RESEARCH_KEY;
        String radianceKey = AstralResearchCategoryRegistration.RADIANCE_RESEARCH_KEY;
        if (!isResearchActuallyComplete(player, altarKey)
                && !hasActionCompleted(player, altarKey)) {
            return;
        }
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null || knowledge.isResearchComplete(radianceKey)) {
            return;
        }
        // Radiance is unlocked by completing the colored altar research.
        // Complete it directly instead of routing through the generic
        // action-research gate, which otherwise leaves it at stage 1/2.
        ResearchEntry entry = ResearchCategories.getResearch(radianceKey);
        knowledge.addResearch(radianceKey);
        knowledge.setResearchFlag(radianceKey, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        int completedStage = entry != null && entry.getStages() != null
                ? entry.getStages().length + 1 : 3;
        knowledge.setResearchStage(radianceKey, completedStage);
        syncKnowledge(player);
    }
}
