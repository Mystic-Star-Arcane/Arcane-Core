package com.arcanecore.compat.astralsorcery;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchEntry;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Bridges Astral Sorcery's item/block progression to Arcane Core's Thaumcraft
 * research progression. The gate is deliberately fail-open for entries that
 * have no research relation, so unrelated Astral content remains usable.
 */
public final class AstralResearchGate {
    private static final String ASTRAL_DOMAIN = "astralsorcery";
    private static final Map<String, String> STACK_TO_RESEARCH = new LinkedHashMap<>();
    private static final Map<String, Set<String>> RESEARCH_PARENTS = new LinkedHashMap<>();
    private static final Map<String, List<String>> EXPLICIT_RESEARCH = new LinkedHashMap<>();
    private static final Map<String, String> WAND_AUGMENT_RESEARCH = new LinkedHashMap<>();
    private static volatile boolean initialized;

    private static final String[] RESEARCH_CLASSES = {
            "com.arcanecore.compat.astralsorcery.AstralResearchProgression",
            "com.arcanecore.compat.astralsorcery.AstralResearchCraftProgression",
            "com.arcanecore.compat.astralsorcery.AstralResearchEvents",
            "thaumcraft.api.research.ResearchHelper",
            "thaumcraft.common.lib.research.ResearchManager"
    };

    static {
        addExplicit("astralsorcery:itemconstellationpaper", "RESEARCHCPAPERNAME");
        addExplicit("astralsorcery:itemwand", "RESEARCHWANDNAME");
        addExplicit("astralsorcery:blockaltar", "RESEARCHALTAR1NAME");
        addExplicit("astralsorcery:blockaltar:3", "RESEARCHALTAR4NAME");
        WAND_AUGMENT_RESEARCH.put("astralsorcery.constellation.armara", "RESEARCHATT_WAND_ARMARANAME");
        WAND_AUGMENT_RESEARCH.put("astralsorcery.constellation.vicio", "RESEARCHATT_WAND_VICIONAME");
        WAND_AUGMENT_RESEARCH.put("astralsorcery.constellation.discidia", "RESEARCHATT_WAND_DISCIDIANAME");
        WAND_AUGMENT_RESEARCH.put("astralsorcery.constellation.aevitas", "RESEARCHATT_WAND_AEVITASNAME");
        WAND_AUGMENT_RESEARCH.put("astralsorcery.constellation.evorsio", "RESEARCHATT_WAND_EVORSIONAME");
        addParent("ASTRALSORCERYJOURNALCLUSTERDISCOVERYNAME", "CELESTIALSCANNING");
        addParent("RESEARCHWANDNAME", "ASTRALSORCERYJOURNALCLUSTERDISCOVERYNAME");
        addParent("RESEARCHATT_WAND_ARMARANAME", "RESEARCHATT_WANDSNAME");
        addParent("RESEARCHATT_WAND_VICIONAME", "RESEARCHATT_WANDSNAME");
        addParent("RESEARCHATT_WAND_DISCIDIANAME", "RESEARCHATT_WANDSNAME");
        addParent("RESEARCHATT_WAND_AEVITASNAME", "RESEARCHATT_WANDSNAME");
        addParent("RESEARCHATT_WAND_EVORSIONAME", "RESEARCHATT_WANDSNAME");
    }

    private AstralResearchGate() {
    }

    public static boolean isAstralLoaded() {
        return Loader.isModLoaded(ASTRAL_DOMAIN);
    }

    public static boolean isResearchLocked(EntityPlayer player, ItemStack stack) {
        return isResearchUseLocked(player, stack);
    }

    /** Gate for using an Astral item: prerequisite and its own research. */
    public static boolean isResearchUseLocked(EntityPlayer player, ItemStack stack) {
        if (player == null || !isAstralStack(stack) || !isAstralLoaded()
                || isMarbleStack(stack) || isUnrestrictedKnowledgeShareStack(stack)
                || isUnrestrictedCrystalStack(stack)) {
            return false;
        }
        return isUseLockedForKeys(player, resolveResearchKeys(stack));
    }

    /** Gate for crafting: prerequisite only; the output may complete its own research. */
    public static boolean isResearchCraftingLocked(EntityPlayer player, ItemStack stack) {
        if (player == null || !isAstralStack(stack) || !isAstralLoaded()
                || isMarbleStack(stack) || isUnrestrictedKnowledgeShareStack(stack)
                || isUnrestrictedCrystalStack(stack)) {
            return false;
        }
        return isPrerequisiteLockedForKeys(player, resolveResearchKeys(stack));
    }

    public static boolean isResearchLocked(EntityPlayer player, Block block) {
        if (player == null || block == null || !isAstralLoaded()
                || isMarbleStack(new ItemStack(block, 1, 0))) {
            return false;
        }
        return isUseLockedForKeys(player, resolveResearchKeys(block));
    }

    public static boolean isResearchLocked(EntityPlayer player, World world,
                                           net.minecraft.util.math.BlockPos pos) {
        if (player == null || world == null || pos == null || !isAstralLoaded()) {
            return false;
        }
        net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block == null || isMarbleStack(new ItemStack(block, 1, 0))) {
            return false;
        }
        int metadata;
        try {
            metadata = block.getMetaFromState(state);
        } catch (Throwable ignored) {
            metadata = 0;
        }
        return isResearchUseLocked(player, new ItemStack(block, 1, metadata));
    }

    public static boolean isConstellationPaper(ItemStack stack) {
        return registryId(stack).equals("astralsorcery:itemconstellationpaper");
    }

    /**
     * Knowledge sharing is the progression-independent delivery mechanism for
     * research. It must remain usable even when the scroll's own Astral
     * research entry has not been unlocked yet.
     */
    public static boolean isUnrestrictedKnowledgeShareStack(ItemStack stack) {
        return "astralsorcery:itemknowledgeshare".equals(registryId(stack));
    }

    /** The ordinary rock crystal is exempt from all of our research restrictions. */
    public static boolean isUnrestrictedCrystalStack(ItemStack stack) {
        return "astralsorcery:itemrockcrystalsimple".equals(registryId(stack));
    }

    /** Completes the research associated with a newly crafted or collected item. */
    public static void unlockForStack(EntityPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty() || !isAstralLoaded()) {
            return;
        }
        ensureInitialized();
        if (isConstellationPaper(stack)) {
            AstralResearchProgression.observeScannedObject(player, stack);
        }
        for (String key : resolveResearchKeys(stack)) {
            if (prerequisitesComplete(player, key)) {
                completeResearch(player, key);
            }
        }
    }

    private static boolean isPrerequisiteLockedForKeys(EntityPlayer player, Set<String> keys) {
        if (keys.isEmpty()) {
            return false;
        }
        ensureInitialized();
        for (String key : keys) {
            Set<String> parents = parentsFor(key);
            if (!parents.isEmpty() && !prerequisitesComplete(player, key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isUseLockedForKeys(EntityPlayer player, Set<String> keys) {
        if (keys.isEmpty()) {
            return false;
        }
        ensureInitialized();
        for (String key : keys) {
            if (!prerequisitesComplete(player, key)
                    || !isResearchCompleteStrict(player, key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isResearchCompleteStrict(EntityPlayer player, String key) {
        try {
            return AstralResearchProgression.isResearchActuallyComplete(player, key);
        } catch (Throwable ignored) {
            // Do not fail open when the strict research state cannot be read.
            return false;
        }
    }

    private static Set<String> resolveResearchKeys(ItemStack stack) {
        ensureInitialized();
        if (!isAstralStack(stack)) {
            return Collections.emptySet();
        }
        String stackId = registryId(stack);
        Set<String> result = resolveResearchKeys(stackId + ":" + stack.getMetadata());
        if (result.isEmpty()) {
            result = new LinkedHashSet<>(resolveResearchKeys(stackId));
        }
        if ("astralsorcery:itemwand".equals(registryId(stack))) {
            String augment = wandAugmentName(stack);
            if (augment != null) {
                String research = WAND_AUGMENT_RESEARCH.get(augment);
                if (research != null) {
                    // Keep the base wand research and add the constellation-
                    // specific entry. The latter is never inferred from the
                    // item id alone; its NBT must match exactly.
                    result.add(research);
                }
            }
        }
        // Explicit item mappings are authoritative. A shared icon may match
        // several research entries; adding all of them would make an unrelated
        // locked entry block the actual recipe. Use icon matching only when
        // the item has no explicit research mapping.
        if (result.isEmpty()) {
            try {
                result.addAll(AstralResearchCraftProgression.researchKeysForStack(stack));
            } catch (Throwable ignored) {
                // Research registration can be unavailable during early startup.
            }
        }
        return result;
    }

    private static String wandAugmentName(ItemStack stack) {
        if (stack == null || stack.isEmpty() ||
                !"astralsorcery:itemwand".equals(registryId(stack)) ||
                !stack.hasTagCompound()) {
            return null;
        }
        NBTTagCompound root = stack.getTagCompound();
        NBTTagCompound astral = root.hasKey("astralsorcery", 10)
                ? root.getCompoundTag("astralsorcery") : root;
        if (!astral.hasKey("AugmentName", 8)) {
            return null;
        }
        String value = astral.getString("AugmentName");
        return value == null || value.trim().isEmpty()
                ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    public static String wandAugmentResearchKey(ItemStack stack) {
        String augment = wandAugmentName(stack);
        return augment == null ? null : WAND_AUGMENT_RESEARCH.get(augment);
    }

    /** Builds the exact itemwand stack required by an attunement research. */
    public static ItemStack attunedWandForResearch(String researchKey) {
        String augment = null;
        for (Map.Entry<String, String> entry : WAND_AUGMENT_RESEARCH.entrySet()) {
            if (entry.getValue().equals(researchKey)) {
                augment = entry.getKey();
                break;
            }
        }
        if (augment == null) {
            return ItemStack.EMPTY;
        }
        Item item = Item.getByNameOrId("astralsorcery:itemwand");
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = new ItemStack(item, 1, 0);
        NBTTagCompound astral = new NBTTagCompound();
        astral.setString("AugmentName", augment);
        NBTTagCompound root = new NBTTagCompound();
        root.setTag("astralsorcery", astral);
        result.setTagCompound(root);
        return result;
    }

    public static boolean isWandAugmentResearchKey(String key) {
        return key != null && WAND_AUGMENT_RESEARCH.containsValue(key);
    }

    /** Never apply an Astral research gate to vanilla or unrelated-mod content. */
    private static boolean isAstralStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem() == null) {
            return false;
        }
        ResourceLocation id = stack.getItem().getRegistryName();
        return id != null && ASTRAL_DOMAIN.equals(id.getResourceDomain());
    }

    private static boolean isMarbleStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem() == null) {
            return false;
        }
        net.minecraft.util.ResourceLocation itemId = stack.getItem().getRegistryName();
        if (itemId == null) {
            itemId = net.minecraft.item.Item.REGISTRY.getNameForObject(stack.getItem());
        }
        net.minecraft.block.Block block = net.minecraft.block.Block.getBlockFromItem(stack.getItem());
        net.minecraft.util.ResourceLocation blockId = block == null ? null : block.getRegistryName();
        String itemPath = itemId == null ? "" : itemId.getResourcePath().toLowerCase(Locale.ROOT);
        String blockPath = blockId == null ? "" : blockId.getResourcePath().toLowerCase(Locale.ROOT);
        String unlocalized = stack.getItem().getUnlocalizedName().toLowerCase(Locale.ROOT);
        String className = stack.getItem().getClass().getName().toLowerCase(Locale.ROOT);
        boolean marbleName = itemPath.contains("marble")
                || blockPath.contains("marble")
                || unlocalized.contains("marble")
                || className.contains("marble");
        if (!marbleName) {
            return false;
        }
        boolean astralRegistry = (itemId != null && ASTRAL_DOMAIN.equals(itemId.getResourceDomain()))
                || (blockId != null && ASTRAL_DOMAIN.equals(blockId.getResourceDomain()));
        if (astralRegistry) {
            return true;
        }
        return itemId == null && blockId == null
                && (unlocalized.contains("astralsorcery") || className.contains("astralsorcery"));
    }

    /** Used by crafting-container mixins to keep marble items movable. */
    public static boolean isUnrestrictedMarbleStack(ItemStack stack) {
        return isMarbleStack(stack);
    }

    private static Set<String> resolveResearchKeys(Block block) {
        ensureInitialized();
        return resolveResearchKeys(new ItemStack(block, 1, 0));
    }

    private static Set<String> resolveResearchKeys(String id) {
        if (id == null || id.isEmpty()) {
            return Collections.emptySet();
        }
        List<String> explicit = EXPLICIT_RESEARCH.get(id);
        // Explicit mappings are the authoritative relation for the few
        // content items whose icon is shared by several research entries.
        // Do not union unrelated icon matches with these mappings.
        if (explicit != null && !explicit.isEmpty()) {
            return new LinkedHashSet<>(explicit);
        }
        Set<String> result = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : STACK_TO_RESEARCH.entrySet()) {
            if (matchesId(entry.getKey(), id)) {
                result.add(entry.getValue());
            }
        }
        return result;
    }

    private static boolean matchesId(String pattern, String id) {
        if (pattern.equals(id)) {
            return true;
        }
        if (pattern.endsWith(":*") && id.equals(pattern.substring(0, pattern.length() - 2))) {
            return true;
        }
        return pattern.endsWith("*") && id.startsWith(pattern.substring(0, pattern.length() - 1));
    }

    private static boolean prerequisitesComplete(EntityPlayer player, String key) {
        Set<String> parents = parentsFor(key);
        if (parents.isEmpty()) {
            return true;
        }
        for (String parent : parents) {
            Boolean complete = queryResearchComplete(player, parent);
            // If an optional compatibility API is unavailable, do not make
            // every Astral recipe unusable. Existing Arcane Core progression
            // is tried first, followed by Thaumcraft's research helpers.
            if (complete == null || !complete) {
                return false;
            }
        }
        return true;
    }

    private static Set<String> parentsFor(String key) {
        Set<String> result = new LinkedHashSet<>();
        for (Map.Entry<String, Set<String>> entry : RESEARCH_PARENTS.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                for (String parent : entry.getValue()) {
                    String normalized = normalizeResearchKey(parent);
                    if (!normalized.isEmpty()) {
                        result.add(normalized);
                    }
                }
            }
        }
        // The registered Thaumcraft entry is the runtime source of truth.
        // This also handles research keys/parents normalized by the category
        // registration instead of relying only on the imported JSON.
        try {
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (entry != null && entry.getParents() != null) {
                for (String parent : entry.getParents()) {
                    String normalized = normalizeResearchKey(parent);
                    if (!normalized.isEmpty()) {
                        result.add(normalized);
                    }
                }
            }
        } catch (Throwable ignored) {
            // The category can be unavailable during early startup.
        }
        return result;
    }

    /**
     * Returns the merged prerequisite set from the imported research data and
     * the live Thaumcraft research entry. The progression layer uses the same
     * source as the crafting gate so a completed task cannot bypass a parent
     * that was supplied by JSON rather than copied onto the runtime entry.
     */
    public static Set<String> researchParents(String key) {
        ensureInitialized();
        return new LinkedHashSet<>(parentsFor(key));
    }

    private static String normalizeResearchKey(String rawKey) {
        if (rawKey == null) {
            return "";
        }
        String normalized = rawKey.trim();
        while (normalized.startsWith("~")) {
            normalized = normalized.substring(1);
        }
        if (normalized.startsWith("research.")) {
            normalized = normalized.substring("research.".length());
        }
        if (normalized.endsWith(".name")) {
            normalized = normalized.substring(0, normalized.length() - ".name".length());
        }
        int separator = normalized.indexOf('@');
        if (separator >= 0) {
            normalized = normalized.substring(0, separator);
        }
        return normalized;
    }

    private static Boolean queryResearchComplete(EntityPlayer player, String key) {
        try {
            return AstralResearchProgression.isResearchActuallyComplete(player, key);
        } catch (Throwable ignored) {
            // Keep the reflection fallback for compatibility with old saves.
        }
        String[] preferred = {"isResearchComplete", "isComplete"};
        for (String className : RESEARCH_CLASSES) {
            try {
                Class<?> type = Class.forName(className);
                for (String name : preferred) {
                    for (Method method : type.getDeclaredMethods()) {
                        if (!method.getName().equals(name)
                                || method.getReturnType() != boolean.class
                                || !Modifier.isStatic(method.getModifiers())) {
                            continue;
                        }
                        Object value = invokePlayerKey(method, player, key);
                        if (value instanceof Boolean) {
                            return (Boolean) value;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Continue with the next progression implementation.
            }
        }
        return null;
    }

    private static void completeResearch(EntityPlayer player, String key) {
        // Never use the reflection fallback to bypass Arcane Core's strict
        // prerequisite/action rules. This also covers a task completed before
        // its visible research prerequisite was unlocked.
        if (!prerequisitesComplete(player, key)) {
            return;
        }
        try {
            if (AstralResearchProgression.isActionResearch(key)
                    && !AstralResearchProgression.hasActionCompleted(player, key)) {
                return;
            }
        } catch (Throwable ignored) {
            return;
        }
        try {
            AstralResearchProgression.completeResearchForGate(player, key);
            return;
        } catch (Throwable ignored) {
            // Keep the reflection fallback for compatibility.
        }
        String[] preferred = {
                "completeResearch", "unlockResearch", "grantResearch",
                "setResearchComplete", "finishResearch", "discoverResearch",
                "complete", "unlock"
        };
        for (String className : RESEARCH_CLASSES) {
            try {
                Class<?> type = Class.forName(className);
                for (String name : preferred) {
                    for (Method method : type.getDeclaredMethods()) {
                        if (!method.getName().equals(name)
                                || !Modifier.isStatic(method.getModifiers())
                                || method.getReturnType() != void.class
                                && method.getReturnType() != boolean.class) {
                            continue;
                        }
                        Object value = invokePlayerKey(method, player, key);
                        if (value != null || method.getReturnType() == void.class) {
                            return;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Continue with the next progression implementation.
            }
        }
    }

    private static Object invokePlayerKey(Method method, EntityPlayer player, String key) {
        Class<?>[] parameters = method.getParameterTypes();
        if (parameters.length != 2) {
            return null;
        }
        boolean firstPlayer = acceptsPlayer(parameters[0], player);
        boolean secondPlayer = acceptsPlayer(parameters[1], player);
        if (firstPlayer == secondPlayer) {
            return null;
        }
        try {
            method.setAccessible(true);
            Object[] args = firstPlayer ? new Object[]{player, key} : new Object[]{key, player};
            return method.invoke(null, args);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean acceptsPlayer(Class<?> type, EntityPlayer player) {
        return type.isAssignableFrom(player.getClass())
                || type.isAssignableFrom(EntityPlayer.class);
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (AstralResearchGate.class) {
            if (initialized) {
                return;
            }
            loadResearchJson();
            inspectProgressionClass("com.arcanecore.compat.astralsorcery.AstralResearchProgression");
            inspectProgressionClass("com.arcanecore.compat.astralsorcery.AstralResearchCraftProgression");
            initialized = true;
        }
    }

    private static void loadResearchJson() {
        String[] paths = {
                "assets/arcane_core/astralsorcery.json",
                "assets/arcane_core/research/astralsorcery.json",
                "assets/arcane_core/research/ASTRALSORCERY.json",
                "astralsorcery.json",
                "ASTRALSORCERY.json"
        };
        ClassLoader loader = AstralResearchGate.class.getClassLoader();
        for (String path : paths) {
            try (InputStream stream = loader.getResourceAsStream(path)) {
                if (stream == null) {
                    continue;
                }
                JsonElement root = new JsonParser().parse(
                        new InputStreamReader(stream, StandardCharsets.UTF_8));
                parseResearchJson(root);
                return;
            } catch (Throwable ignored) {
                // Try the next supported resource location.
            }
        }
    }

    private static void parseResearchJson(JsonElement element) {
        parseResearchJson(element, null);
    }

    /** Parses nested stage data while retaining the containing research key. */
    private static void parseResearchJson(JsonElement element, String inheritedKey) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement child : array) {
                parseResearchJson(child, inheritedKey);
            }
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject object = element.getAsJsonObject();
        String key = stringValue(object.get("key"));
        if (key == null) {
            key = stringValue(object.get("researchKey"));
        }
        if (key == null) {
            key = inheritedKey;
        }
        if (key != null) {
            collectParents(object.get("parents"), key);
            collectParents(object.get("parent"), key);
            collectRegistryIds(object.get("icons"), key);
            collectRegistryIds(object.get("icon"), key);
            collectRegistryIds(object.get("output"), key);
            collectRegistryIds(object.get("result"), key);
        }
        for (Map.Entry<String, JsonElement> child : object.entrySet()) {
            // The Astral research JSON stores the actual target item in a
            // nested stage's craft/obtain field. The old parser only inspected
            // top-level icons, so most recipes were never gated at all.
            if (key != null && isResearchOutputField(child.getKey())) {
                collectRegistryIds(child.getValue(), key);
            }
            parseResearchJson(child.getValue(), key);
        }
    }

    private static boolean isResearchOutputField(String name) {
        return name != null
                && ("craft".equalsIgnoreCase(name)
                || "obtain".equalsIgnoreCase(name)
                || "output".equalsIgnoreCase(name)
                || "result".equalsIgnoreCase(name)
                || "icons".equalsIgnoreCase(name)
                || "icon".equalsIgnoreCase(name));
    }

    private static void collectParents(JsonElement element, String key) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectParents(child, key);
            }
            return;
        }
        String parent = stringValue(element);
        if (parent != null && !parent.isEmpty()) {
            addParent(key, parent);
        }
    }

    private static void collectRegistryIds(JsonElement element, String key) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String value = element.getAsString().toLowerCase(Locale.ROOT);
            int start = value.indexOf(ASTRAL_DOMAIN + ":");
            if (start >= 0) {
                String registry = value.substring(start);
                int end = registry.length();
                for (char separator : new char[]{';', ' ', '\t', '<', '>'}) {
                    int index = registry.indexOf(separator);
                    if (index >= 0 && index < end) {
                        end = index;
                    }
                }
                registry = registry.substring(0, end);
                if (!registry.isEmpty()) {
                    registerStack(registry, key);
                }
            }
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectRegistryIds(child, key);
            }
            return;
        }
        if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                collectRegistryIds(entry.getValue(), key);
            }
        }
    }

    private static void inspectProgressionClass(String className) {
        try {
            Class<?> type = Class.forName(className);
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                inspectObject(field.get(null), Collections.newSetFromMap(new IdentityHashMap<>()));
            }
            for (Method method : type.getDeclaredMethods()) {
                String name = method.getName().toLowerCase(Locale.ROOT);
                if (!Modifier.isStatic(method.getModifiers()) || method.getParameterTypes().length != 1
                        || method.getParameterTypes()[0] != String.class
                        || !(name.contains("parent") || name.contains("prerequisite")
                        || name.contains("require"))) {
                    continue;
                }
                method.setAccessible(true);
                addParentResult(method.invoke(null, ""));
            }
        } catch (Throwable ignored) {
            // Reflection is only an optional bridge for existing progression code.
        }
    }

    private static void inspectObject(Object value, Set<Object> visited) {
        if (value == null || visited.contains(value)) {
            return;
        }
        visited.add(value);
        if (value instanceof Map) {
            for (Object entryObject : ((Map<?, ?>) value).entrySet()) {
                Map.Entry<?, ?> entry = (Map.Entry<?, ?>) entryObject;
                String research = researchString(entry.getKey());
                if (research == null) {
                    research = researchString(entry.getValue());
                }
                String id = registryId(entry.getKey());
                if (id == null) {
                    id = registryId(entry.getValue());
                }
                if (research != null && id != null) {
                    registerStack(id, research);
                }
                if (research != null) {
                    addParentResult(entry.getValue(), research);
                }
                inspectObject(entry.getKey(), visited);
                inspectObject(entry.getValue(), visited);
            }
            return;
        }
        if (value instanceof Iterable) {
            for (Object child : (Iterable<?>) value) {
                inspectObject(child, visited);
            }
            return;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                inspectObject(Array.get(value, i), visited);
            }
        }
    }

    private static void addParentResult(Object value) {
        addParentResult(value, null);
    }

    private static void addParentResult(Object value, String research) {
        if (value == null) {
            return;
        }
        if (value instanceof Map) {
            for (Object child : ((Map<?, ?>) value).entrySet()) {
                Map.Entry<?, ?> entry = (Map.Entry<?, ?>) child;
                String key = research == null ? researchString(entry.getKey()) : research;
                if (key != null) {
                    addParentResult(entry.getValue(), key);
                }
            }
            return;
        }
        if (value instanceof Iterable) {
            for (Object child : (Iterable<?>) value) {
                String parent = researchString(child);
                if (research != null && parent != null && !parent.equalsIgnoreCase(research)) {
                    addParent(research, parent);
                }
            }
            return;
        }
        if (value.getClass().isArray()) {
            for (int i = 0; i < Array.getLength(value); i++) {
                addParentResult(Array.get(value, i), research);
            }
            return;
        }
        String parent = researchString(value);
        if (research != null && parent != null && !parent.equalsIgnoreCase(research)) {
            addParent(research, parent);
        }
    }

    private static String researchString(Object value) {
        if (!(value instanceof String)) {
            return null;
        }
        String text = (String) value;
        String upper = text.toUpperCase(Locale.ROOT);
        if (upper.startsWith("RESEARCH") || upper.contains("ASTRALSORCERY")
                || upper.contains("CELESTIAL")) {
            return text;
        }
        return null;
    }

    private static String registryId(Object value) {
        if (value instanceof ItemStack) {
            return registryId(((ItemStack) value).getItem());
        }
        if (value instanceof Item) {
            ResourceLocation name = ((Item) value).getRegistryName();
            return name == null ? null : name.toString().toLowerCase(Locale.ROOT);
        }
        if (value instanceof Block) {
            ResourceLocation name = ((Block) value).getRegistryName();
            return name == null ? null : name.toString().toLowerCase(Locale.ROOT);
        }
        if (value instanceof ResourceLocation) {
            return value.toString().toLowerCase(Locale.ROOT);
        }
        if (value instanceof String) {
            String text = ((String) value).toLowerCase(Locale.ROOT);
            return text.contains(":") && text.startsWith(ASTRAL_DOMAIN + ":") ? text : null;
        }
        return null;
    }

    private static String registryId(ItemStack stack) {
        return stack == null || stack.isEmpty() ? "" : registryId(stack.getItem());
    }

    private static String registryId(Block block) {
        return block == null ? "" : registryId((Object) block);
    }

    private static void registerStack(String id, String research) {
        if (id == null || research == null || id.isEmpty() || research.isEmpty()) {
            return;
        }
        STACK_TO_RESEARCH.putIfAbsent(id.toLowerCase(Locale.ROOT), research);
    }

    private static void addExplicit(String id, String... research) {
        List<String> keys = new ArrayList<>();
        Collections.addAll(keys, research);
        EXPLICIT_RESEARCH.put(id, keys);
    }

    private static void addParent(String research, String parent) {
        RESEARCH_PARENTS.computeIfAbsent(research, ignored -> new LinkedHashSet<>()).add(parent);
    }

    private static String stringValue(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString() : null;
    }
}
