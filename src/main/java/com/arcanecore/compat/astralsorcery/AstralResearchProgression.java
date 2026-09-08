package com.arcanecore.compat.astralsorcery;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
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
    private static final String WAND_FLAG = "arcane_core_astral_wand";
    private static final String ALTAR_FLAG = "arcane_core_astral_altar";

    private AstralResearchProgression() {
    }

    public static boolean isAstralResearch(ResearchEntry entry) {
        return entry != null && AstralResearchCategoryRegistration.CATEGORY.equals(entry.getCategory());
    }

    public static boolean canOpen(EntityPlayer player, ResearchEntry entry) {
        if (!isAstralResearch(entry)) {
            return true;
        }
        return player != null && ResearchManager.doesPlayerHaveRequisites(player, entry.getKey());
    }

    public static boolean shouldRenderIcon(EntityPlayer player, ResearchEntry entry) {
        return !isAstralResearch(entry) || canOpen(player, entry);
    }

    public static void onPlayerTick(EntityPlayer player) {
        if (player == null || player.world == null || player.world.isRemote
                || !Loader.isModLoaded("astralsorcery") || player.ticksExisted % 20 != 0) {
            return;
        }
        if (ResearchCategories.getResearchCategory(AstralResearchCategoryRegistration.CATEGORY) == null) {
            return;
        }

        normalizeBinaryDiscovery(player);

        // Discovery is intentionally completed by the research click handler.
        // Its only prerequisite is CELESTIALSCANNING.

        if (!hasFlag(player, SHRINES_FLAG)
                && ResearchManager.doesPlayerHaveRequisites(player, SHRINES)
                && isNearAncientShrine(player)) {
            setFlag(player, SHRINES_FLAG);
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
    }

    public static void observeThaumometer(EntityPlayer player, ItemStack scanner, BlockPos target) {
        if (player == null || !isScanner(scanner)) {
            return;
        }
        if (target != null) {
            ResourceLocation block = player.world.getBlockState(target).getBlock().getRegistryName();
            if (isBlock(block, "astralsorcery", "blockmarble")) {
                setFlag(player, MARBLE_FLAG);
            }
            if (isBlock(block, "astralsorcery", "blockcustomore")) {
                setFlag(player, ORE_FLAG);
            }
            if (isBlock(block, "astralsorcery", "blockcustomsandore")) {
                setFlag(player, SAND_ORE_FLAG);
            }
        }
        if (isConstellationPaper(player.getHeldItemMainhand())
                || isConstellationPaper(player.getHeldItemOffhand())) {
            setFlag(player, PAPER_FLAG);
        }
    }

    public static void observeCraft(EntityPlayer player, ItemStack crafted) {
        if (player == null || crafted == null || crafted.isEmpty()) {
            return;
        }
        ResourceLocation id = crafted.getItem().getRegistryName();
        if (isItem(id, "astralsorcery", "itemwand")) {
            setFlag(player, WAND_FLAG);
        }
        if (isItem(id, "astralsorcery", "blockaltar") && crafted.getMetadata() == 0) {
            setFlag(player, ALTAR_FLAG);
        }
    }

    public static void observeScannerUse(EntityPlayer player, ItemStack scanner) {
        if (player == null || !isScanner(scanner)) {
            return;
        }
        if (isConstellationPaper(player.getHeldItemMainhand())
                || isConstellationPaper(player.getHeldItemOffhand())) {
            setFlag(player, PAPER_FLAG);
        }
    }

    /**
     * Matches Thaumic Augmentation's base research: once the prerequisite is
     * known, mark this text-bearing entry as fully researched immediately.
     */
    private static void normalizeBinaryDiscovery(EntityPlayer player) {
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        String key = AstralResearchCategoryRegistration.DISCOVERY_KEY;
        if (knowledge.isResearchComplete(key) || knowledge.getResearchStage(key) != 1) {
            return;
        }
        knowledge.setResearchStage(key, 0);
        if (player instanceof EntityPlayerMP) {
            knowledge.sync((EntityPlayerMP) player);
        }
    }

    public static boolean canUnlockDiscovery(EntityPlayer player) {
        return player != null && player.world != null && !player.world.isRemote
                && ResearchManager.doesPlayerHaveRequisites(
                        player, AstralResearchCategoryRegistration.DISCOVERY_KEY);
    }

    public static void unlockDiscovery(EntityPlayer player) {
        String key = AstralResearchCategoryRegistration.DISCOVERY_KEY;
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        knowledge.setResearchStage(key, 2);
        if (player instanceof EntityPlayerMP) {
            knowledge.sync((EntityPlayerMP) player);
        }
    }

    private static void tryComplete(EntityPlayer player, String key) {
        if (isResearchComplete(player, key)
                || !ResearchManager.doesPlayerHaveRequisites(player, key)) {
            return;
        }
        advanceToPendingStage(player, key);
        if (hasRequiredStages(key, player)) {
            ResearchManager.completeResearch(player, key, true);
        }
    }

    private static void advanceToPendingStage(EntityPlayer player, String key) {
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        int guard = 0;
        while (!knowledge.isResearchComplete(key) && knowledge.getResearchStage(key) < 2 && guard++ < 4) {
            if (!ResearchManager.progressResearch(player, key, true)) {
                break;
            }
        }
    }

    private static boolean hasRequiredStages(String key, EntityPlayer player) {
        ResearchEntry entry = ResearchCategories.getResearch(key);
        return entry != null && entry.getStages() != null && entry.getStages().length >= 3
                && ThaumcraftCapabilities.getKnowledge(player).getResearchStage(key) >= 2;
    }

    private static boolean isResearchComplete(EntityPlayer player, String key) {
        return ThaumcraftCapabilities.getKnowledge(player).isResearchComplete(key);
    }

    public static boolean isObservingNightSky(EntityPlayer player) {
        long time = player.world.getWorldTime() % 24000L;
        return time >= 13000L && time <= 23000L
                && player.rotationPitch <= -25.0F
                && player.world.canSeeSky(player.getPosition().up());
    }

    private static boolean isScanner(ItemStack stack) {
        ResourceLocation id = stack == null || stack.isEmpty() ? null : stack.getItem().getRegistryName();
        if (id == null) {
            return false;
        }
        String path = id.getResourcePath().toLowerCase();
        return path.contains("thaumometer") || path.contains("lookingglass") || path.contains("handtelescope");
    }

    private static boolean isConstellationPaper(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && isItem(stack.getItem().getRegistryName(), "astralsorcery", "itemconstellationpaper");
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

    private static boolean hasFlag(EntityPlayer player, String key) {
        return player.getEntityData().getBoolean(key);
    }

    private static void setFlag(EntityPlayer player, String key) {
        player.getEntityData().setBoolean(key, true);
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
}
