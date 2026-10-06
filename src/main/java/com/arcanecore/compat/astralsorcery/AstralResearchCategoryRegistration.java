package com.arcanecore.compat.astralsorcery;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import hellfirepvp.astralsorcery.common.data.research.ResearchNode;
import hellfirepvp.astralsorcery.common.data.research.ResearchProgression;
import hellfirepvp.astralsorcery.common.item.ItemCraftingComponent;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategory;
import thaumcraft.api.research.ResearchEntry;
import thaumcraft.api.research.ResearchStage;
import thaumcraft.api.research.ScanBlock;
import thaumcraft.api.research.ScanItem;
import thaumcraft.api.research.ScanningManager;

/** Registers the test Astral Sorcery data in Thaumcraft's native research browser. */
public final class AstralResearchCategoryRegistration {
    public static final String CATEGORY = "ASTRALSORCERY";
    public static final String DISCOVERY_KEY = "ASTRALSORCERYJOURNALCLUSTERDISCOVERYNAME";
    public static final String SCAN_SHRINE_KEY = "ARCANECORE_ASTRAL_SCAN_ANCIENT_SHRINE";
    public static final String SCAN_PAPER_KEY = "ARCANECORE_ASTRAL_SCAN_CONSTELLATION_PAPER";
    public static final String SCAN_MARBLE_KEY = "ARCANECORE_ASTRAL_SCAN_MARBLE";
    public static final String SCAN_ORE_KEY = "ARCANECORE_ASTRAL_SCAN_CUSTOM_ORE";
    public static final String SCAN_SAND_ORE_KEY = "ARCANECORE_ASTRAL_SCAN_CUSTOM_SAND_ORE";
    public static final String SCAN_STAR_METAL_KEY = "ARCANECORE_ASTRAL_SCAN_STAR_METAL";
    public static final String CRAFT_WAND_KEY = "ARCANECORE_ASTRAL_CRAFT_RESONATING_WAND";
    public static final String CRAFT_ALTAR_KEY = "ARCANECORE_ASTRAL_CRAFT_ALTAR";
    public static final String CRAFT_REQUIREMENT_PREFIX = "ARCANECORE_ASTRAL_CRAFT_";
    public static final String INVENTORY_REQUIREMENT_PREFIX = "ARCANECORE_ASTRAL_INVENTORY_";
    public static final String CRYSTAL_PROPERTY_RESEARCH_KEY = "RESEARCHROCK_CRYSTALSNAME";
    public static final String CRYSTAL_PROPERTY_REQUIREMENT_KEY =
            INVENTORY_REQUIREMENT_PREFIX + CRYSTAL_PROPERTY_RESEARCH_KEY;
    public static final String CRYSTAL_GROWTH_RESEARCH_KEY = "RESEARCHCEL_CRYSTAL_GROWNAME";
    public static final String CRYSTAL_GROWTH_REQUIREMENT_KEY =
            INVENTORY_REQUIREMENT_PREFIX + CRYSTAL_GROWTH_RESEARCH_KEY;
    public static final String STAR_METAL_ORE_RESEARCH_KEY = "RESEARCHSTARMETAL_ORENAME";
    public static final String STAR_METAL_RESEARCH_KEY = "RESEARCHSTARMETAL_RESNAME";
    public static final String STAR_METAL_ORE_REQUIREMENT_KEY =
            INVENTORY_REQUIREMENT_PREFIX + STAR_METAL_ORE_RESEARCH_KEY;
    public static final String BLOCK_TRANSFORMATION_RESEARCH_KEY = "RESEARCHTRANSMUTATION_ORESNAME";
    public static final String BLOCK_TRANSFORMATION_REQUIREMENT_KEY =
            INVENTORY_REQUIREMENT_PREFIX + BLOCK_TRANSFORMATION_RESEARCH_KEY;
    public static final String RADIANCE_RESEARCH_KEY =
            "ASTRALSORCERYJOURNALCLUSTERRADIANCENAME";
    public static final String COLORED_ALTAR_RESEARCH_KEY = "RESEARCHALTAR4NAME";
    private static final String DATA_PATH = "/assets/arcane_core/astralsorcery.json";
    private static final ResourceLocation CATEGORY_ICON = new ResourceLocation(
            "astralsorcery", "textures/items/tome_astral.png");
    private static final ResourceLocation CATEGORY_BACKGROUND = new ResourceLocation(
            "astralsorcery", "textures/gui/guiresbg.png");
    private static final String DEFAULT_ENTRY_ICON = "packagedastral:constellation_focus";
    /** GuiResearchPage expects a texture ResourceLocation for researchIcon. */
    public static final String STAR_METAL_INGOT_ICON =
            "astralsorcery:textures/items/starmetal_ingot.png";
    public static final String MAGMA_BLOCK_ICON =
            "minecraft:textures/blocks/magma.png";
    private static boolean registered;
    private static long nextCraftRequirementCheck;
    private static volatile Set<String> importedAstralResearchKeys;
    private static volatile Map<String, Integer> importedAstralResearchStageCounts;

    private AstralResearchCategoryRegistration() {
    }

    /**
     * Returns the keys that Arcane Core imports from Astral Sorcery's journal.
     *
     * The runtime Thaumcraft registry is intentionally not the only source of
     * truth here. A knowledge-share scroll can be inscribed while the
     * compatibility category is still being repaired, so filtering solely on
     * ResearchCategories would silently discard every Astral entry.
     */
    public static Set<String> importedAstralResearchKeys() {
        ensureImportedResearchMetadata();
        return importedAstralResearchKeys == null
                ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(importedAstralResearchKeys);
    }

    public static boolean isImportedAstralResearchKey(String key) {
        if (key == null || key.trim().isEmpty() || key.startsWith("ARCANECORE_ASTRAL_")) {
            return false;
        }
        ensureImportedResearchMetadata();
        return importedAstralResearchKeys != null && importedAstralResearchKeys.contains(key);
    }

    /** Returns the number of stages in the imported JSON entry, or zero. */
    public static int importedAstralResearchStageCount(String key) {
        ensureImportedResearchMetadata();
        if (importedAstralResearchStageCounts == null || key == null) {
            return 0;
        }
        Integer count = importedAstralResearchStageCounts.get(key);
        return count == null ? 0 : count;
    }

    /**
     * Converts Astral Sorcery's native progression groups into the entries
     * represented by Arcane Core's Thaumcraft ASTRALSORCERY category.
     *
     * Astral's knowledge-share item stores progression ids, not individual
     * journal nodes.  The compatibility category mirrors those same groups,
     * so a scroll containing a native progression must be expanded to the
     * matching visible entries before it is copied into Thaumcraft knowledge.
     * The JSON key set remains authoritative: no guessed or unrelated research
     * key can be written to a scroll.
     */
    public static Set<String> importedAstralResearchForNativeProgression(int[] progressionIds) {
        ensureImportedResearchMetadata();
        Set<String> result = new LinkedHashSet<String>();
        if (progressionIds == null) {
            return result;
        }
        for (int progressionId : progressionIds) {
            ResearchProgression progression = ResearchProgression.getById(progressionId);
            if (progression == null) {
                continue;
            }

            String clusterKey = nativeProgressionClusterKey(progression);
            if (clusterKey != null && isImportedAstralResearchKey(clusterKey)) {
                result.add(clusterKey);
            }

            List<ResearchNode> nodes = progression.getResearchNodes();
            if (nodes == null) {
                continue;
            }
            for (ResearchNode node : nodes) {
                String key = nativeResearchKey(node);
                if (key != null && isImportedAstralResearchKey(key)) {
                    result.add(key);
                }
            }
        }
        return result;
    }

    /**
     * Resolves imported Thaumcraft entries back to Astral Sorcery's native
     * progression groups.  This is the reverse of
     * {@link #importedAstralResearchForNativeProgression(int[])} and is used
     * when an Arcane Core research entry was unlocked directly in Thaumcraft.
     *
     * The returned ids are progression groups, not a guessed prerequisite
     * closure.  The knowledge-share path can therefore grant exactly the
     * corresponding Astral group without silently granting its parents.
     */
    public static Set<Integer> nativeProgressionIdsForImportedResearch(
            Iterable<String> researchKeys) {
        ensureImportedResearchMetadata();
        Set<Integer> result = new LinkedHashSet<Integer>();
        if (researchKeys == null) {
            return result;
        }
        for (String key : researchKeys) {
            if (!isImportedAstralResearchKey(key)) {
                continue;
            }
            for (ResearchProgression progression : ResearchProgression.values()) {
                if (nativeProgressionClusterKey(progression).equals(key)) {
                    result.add(progression.getProgressId());
                    continue;
                }
                List<ResearchNode> nodes = progression.getResearchNodes();
                if (nodes == null) {
                    continue;
                }
                for (ResearchNode node : nodes) {
                    if (key.equals(nativeResearchKey(node))) {
                        result.add(progression.getProgressId());
                        break;
                    }
                }
            }
        }
        return result;
    }

    private static String nativeProgressionClusterKey(ResearchProgression progression) {
        if (progression == null) {
            return null;
        }
        return "ASTRALSORCERYJOURNALCLUSTER" + progression.name() + "NAME";
    }

    private static String nativeResearchKey(ResearchNode node) {
        if (node == null || node.getSimpleName() == null
                || node.getSimpleName().trim().isEmpty()) {
            return null;
        }
        // The compatibility JSON has to retain this historical key because
        // the source Astral node ATT_TRAIT is represented by RESEARCH_1.
        if ("ATT_TRAIT".equals(node.getSimpleName())) {
            return "RESEARCH_1";
        }
        return "RESEARCH" + node.getSimpleName() + "NAME";
    }

    /**
     * Checks both the live registry and the static import list. The latter is
     * needed during the small initialization window before all entries exist.
     */
    public static boolean isAstralResearchKey(String key) {
        if (key == null || key.trim().isEmpty() || key.startsWith("ARCANECORE_ASTRAL_")) {
            return false;
        }
        // The imported journal is authoritative. A pre-existing entry with
        // the same key must not make a genuine Astral entry disappear just
        // because another registration pass assigned its category later.
        if (isImportedAstralResearchKey(key)) {
            return true;
        }
        try {
            ResearchEntry entry = ResearchCategories.getResearch(key);
            if (entry != null) {
                return CATEGORY.equalsIgnoreCase(entry.getCategory());
            }
        } catch (Throwable ignored) {
            // The registry may be iterated during a late initialization hook.
        }
        return false;
    }

    private static void ensureImportedResearchMetadata() {
        if (importedAstralResearchKeys != null && importedAstralResearchStageCounts != null) {
            return;
        }
        synchronized (AstralResearchCategoryRegistration.class) {
            if (importedAstralResearchKeys != null && importedAstralResearchStageCounts != null) {
                return;
            }
            Set<String> keys = new LinkedHashSet<String>();
            Map<String, Integer> stageCounts = new LinkedHashMap<String, Integer>();
            try {
                JsonObject root = readRoot();
                JsonArray entries = root == null ? null : root.getAsJsonArray("entries");
                if (entries != null) {
                    for (JsonElement element : entries) {
                        if (element == null || !element.isJsonObject()) {
                            continue;
                        }
                        JsonObject object = element.getAsJsonObject();
                        String key = string(object, "key");
                        String category = string(object, "category");
                        if (key == null || key.trim().isEmpty()
                                || category == null
                                || !CATEGORY.equalsIgnoreCase(category.trim())) {
                            continue;
                        }
                        keys.add(key);
                        JsonArray stages = object.getAsJsonArray("stages");
                        stageCounts.put(key, stages == null ? 0 : stages.size());
                    }
                }
            } catch (Throwable error) {
                System.err.println("[Arcane Core] Failed to read Astral research key metadata: "
                        + error.getMessage());
            }
            importedAstralResearchKeys = keys;
            importedAstralResearchStageCounts = stageCounts;
        }
    }

    public static void register() {
        if (registered || !Loader.isModLoaded("astralsorcery")) {
            return;
        }
        System.out.println("[Arcane Core] ASTRAL_REGISTER_BEGIN");
        try {
            if (ResearchCategories.researchCategories.containsKey(CATEGORY)) {
                registered = true;
                repairResearchEntries();
                return;
            }
            ResearchCategories.registerCategory(CATEGORY, "CELESTIALSCANNING", new AspectList(),
                    CATEGORY_ICON, CATEGORY_BACKGROUND);
            JsonObject root = readRoot();
            if (root != null) {
                JsonArray entries = root.getAsJsonArray("entries");
                if (entries != null) {
                    registerEntries(entries);
            normalizeGeneratedRequirements();
                    registerScanRequirements();
                }
            }
            registered = true;
            System.out.println("[Arcane Core] ASTRAL_REGISTERED category=" + CATEGORY
                    + " entries=" + ResearchCategories.getResearchCategory(CATEGORY).research.size());
        } catch (Throwable error) {
            System.err.println("[Arcane Core] Failed to register Astral Sorcery research: "
                    + error.getMessage());
            error.printStackTrace();
        }
            sanitizeDiscoveryRequirements();
}

    /**
     * Astral Sorcery initializes some altar recipes after the research
     * category is created. Retry the real-recipe check after the first world
     * tick so those entries also receive their native-looking requirement.
     */
    public static void ensureLateCraftRequirements() {
        // ResearchCategories.research is iterated by GuiResearchBrowser while
        // rendering. All generated entries are prepared during registration;
        // never rebuild or mutate that map from a render/tick callback.
    }

    /** Repairs all imported entries after AstralSorcery has registered the category. */
    private static void repairResearchEntries() {
        try {
            JsonObject root = readRoot();
            JsonArray entries = root == null ? null : root.getAsJsonArray("entries");
            if (entries == null) return;
            registerEntries(entries);
            for (JsonElement element : entries) {
                if (element == null || !element.isJsonObject()) continue;
                JsonObject object = element.getAsJsonObject();
                String key = string(object, "key");
                if (key == null || key.isEmpty()) continue;
                ResearchEntry entry = ResearchCategories.getResearch(key);
                if (entry == null) continue;
                int[] location = ints(object.get("location"));
                entry.setCategory(CATEGORY);
                entry.setName(string(object, "name") == null ? key : string(object, "name"));
                entry.setDisplayColumn(location[0]);
                entry.setDisplayRow(location[1]);
                entry.setMeta(meta(object.get("meta")));
                Object[] icons = entryIcons(object);
                if (icons.length == 0) {
                    ItemStack fallback = defaultEntryIconStack();
                    if (fallback != null && !fallback.isEmpty()) icons = new Object[]{fallback.copy()};
                }
                entry.setIcons(icons);
                List<String> parents = strings(object.get("parents"));
                if (DISCOVERY_KEY.equals(key)) {
                    parents = new ArrayList<String>();
                    parents.add("CELESTIALSCANNING");
                }
                entry.setParents(parents.toArray(new String[parents.size()]));
                List<String> siblings = strings(object.get("siblings"));
                entry.setSiblings(siblings.toArray(new String[siblings.size()]));
                ItemStack craftIcon = (DISCOVERY_KEY.equals(key)
                        || "RESEARCHCPAPERNAME".equals(key)
                        || "RESEARCHSHRINESNAME".equals(key)
                        || STAR_METAL_RESEARCH_KEY.equals(key))
                        ? ItemStack.EMPTY : craftRequirementIcon(object);
                ResearchStage[] refreshedStages = stages(object.get("stages"), key, parents, craftIcon);
                if (refreshedStages.length > 0) entry.setStages(refreshedStages);
                if (DISCOVERY_KEY.equals(key)) clearDiscoveryRequirements(entry);
                if ("RESEARCHCPAPERNAME".equals(key)) clearCraftRequirement(entry, craftRequirementKey(key));
                if ("RESEARCHSHRINESNAME".equals(key)) {
                    ResearchCategories.getResearchCategory(CATEGORY).research.remove(
                            craftRequirementKey(key));
                    clearCraftRequirement(entry, craftRequirementKey(key));
                }
                if (DISCOVERY_KEY.equals(key)) {
                    ResearchStage[] discoveryStages = entry.getStages();
                    if (discoveryStages != null) {
                        for (ResearchStage stage : discoveryStages) {
                            if (stage == null) continue;
                            stage.setResearch(new String[0]);
                            stage.setResearchIcon(new String[0]);
                            stage.setCraft(new Object[0]);
                            stage.setCraftReference(new int[0]);
                        }
                        if (discoveryStages.length > 0 && discoveryStages[0] != null) {
                            discoveryStages[0].setResearch(new String[]{"CELESTIALSCANNING"});
                            discoveryStages[0].setResearchIcon(new String[]{""});
                        }
                    }
                }
            }
            registerScanRequirements();
        } catch (Throwable error) {
            System.err.println("[Arcane Core] Failed to repair Astral research entries: " + error.getMessage());
        }
            normalizeGeneratedRequirements();
        sanitizeDiscoveryRequirements();
}

    private static void registerEntries(JsonArray entries) {
        Map<String, JsonObject> byKey = new LinkedHashMap<String, JsonObject>();
        for (JsonElement element : entries) {
            if (element != null && element.isJsonObject()) {
                JsonObject object = element.getAsJsonObject();
                String key = string(object, "key");
                if (key != null && !key.isEmpty()) {
                    byKey.put(key, object);
                }
            }
        }
        for (JsonObject entry : byKey.values()) {
            try {
                registerEntry(entry);
            } catch (Throwable error) {
                System.err.println("[Arcane Core] Failed to register Astral research entry "
                        + string(entry, "key") + ": " + error.getMessage());
            }
        }
    }

    private static void registerEntry(JsonObject object) throws Exception {
        String key = string(object, "key");
        if (key == null || key.isEmpty() || ResearchCategories.getResearch(key) != null) {
            return;
        }
        int[] location = ints(object.get("location"));
        String name = string(object, "name");
        ResearchEntry entry = new ResearchEntry();
        entry.setKey(key);
        entry.setCategory(CATEGORY);
        entry.setName(name == null ? key : name);
        entry.setDisplayColumn(location[0]);
        entry.setDisplayRow(location[1]);
        entry.setIcons(entryIcons(object));
        ItemStack craftIcon = (DISCOVERY_KEY.equals(key)
                    || "RESEARCHCPAPERNAME".equals(key)
                    || "RESEARCHSHRINESNAME".equals(key)
                    || STAR_METAL_RESEARCH_KEY.equals(key))
                    ? ItemStack.EMPTY : craftRequirementIcon(object);
        List<String> parents = strings(object.get("parents"));
        if (DISCOVERY_KEY.equals(key)) {
            parents = new ArrayList<String>();
            parents.add("CELESTIALSCANNING");
        }
        if (!parents.isEmpty()) {
            entry.setParents(parents.toArray(new String[parents.size()]));
        }
        List<String> siblings = strings(object.get("siblings"));
        if (!siblings.isEmpty()) {
            entry.setSiblings(siblings.toArray(new String[siblings.size()]));
        }
        entry.setMeta(meta(object.get("meta")));
        ResearchStage[] stages = stages(object.get("stages"), key, parents, craftIcon);
        if (stages.length > 0) {
            entry.setStages(stages);
        }
        if (DISCOVERY_KEY.equals(key)) clearDiscoveryRequirements(entry);
        if ("RESEARCHCPAPERNAME".equals(key)) clearCraftRequirement(entry, craftRequirementKey(key));
        ResearchCategories.getResearchCategory(CATEGORY).research.put(key, entry);
        if (craftIcon != null && !craftIcon.isEmpty()
                && !"RESEARCHCPAPERNAME".equals(key)
                && !"RESEARCHWANDNAME".equals(key)
                && !"RESEARCHALTAR1NAME".equals(key)
                && !"RESEARCHSHRINESNAME".equals(key)
                && !STAR_METAL_RESEARCH_KEY.equals(key)) {
            registerCraftRequirement(craftRequirementKey(key), craftIcon);
        }
    }

    private static ResearchStage[] stages(JsonElement value, String key, List<String> parents,
                                          ItemStack craftIcon) throws Exception {
        List<String> textKeys = new ArrayList<String>();
        JsonArray array = value != null && value.isJsonArray() ? value.getAsJsonArray() : null;
        if (array != null) {
            for (JsonElement element : array) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject object = element.getAsJsonObject();
                JsonElement keysValue = object.get("textKeys");
                if (keysValue != null && keysValue.isJsonArray()) {
                    for (JsonElement keyValue : keysValue.getAsJsonArray()) {
                        if (keyValue != null && keyValue.isJsonPrimitive()) {
                            addTextKey(textKeys, keyValue.getAsString());
                        }
                    }
                }
                addTextKey(textKeys, string(object, "text"));
            }
        }

        ResearchStage[] result = new ResearchStage[2];
        for (int index = 0; index < result.length; index++) {
            result[index] = new AstralResearchStage(textKeys);
        }
        List<String> requirementKeys = researchRequirementKeys(key, parents);
        if (craftIcon != null && !craftIcon.isEmpty()
                && !DISCOVERY_KEY.equals(key)
                && !"RESEARCHCPAPERNAME".equals(key)
                && !"RESEARCHWANDNAME".equals(key)
                && !"RESEARCHALTAR1NAME".equals(key)
                && !"RESEARCHSHRINESNAME".equals(key)
                && !STAR_METAL_RESEARCH_KEY.equals(key)) {
            addResearchRequirement(requirementKeys, craftRequirementKey(key));
        }
        if (!requirementKeys.isEmpty()) {
            String[] researchKeys = requirementKeys.toArray(new String[requirementKeys.size()]);
            result[0].setResearch(researchKeys);
            result[0].setResearchIcon(new String[researchKeys.length]);
        }
        return result;
    }

    private static void addTextKey(List<String> textKeys, String value) {
        if (value != null && !value.trim().isEmpty() && !textKeys.contains(value)) {
            textKeys.add(value);
        }
    }

    /** Text is shared by all registered stages; discovery itself is loaded with one stage. */
    private static final class AstralResearchStage extends ResearchStage {
        private final String[] textKeys;

        private AstralResearchStage(List<String> textKeys) {
            this.textKeys = textKeys.toArray(new String[textKeys.size()]);
            setText(this.textKeys.length > 0 ? this.textKeys[0] : "");
            setResearchIcon(new String[0]);
        }

        private void setResearchRequirements(String[] research, String[] icons) {
            setResearch(research);
            setResearchIcon(icons == null ? new String[research == null ? 0 : research.length] : icons);
        }

        @Override
        public String getTextLocalized() {
            StringBuilder result = new StringBuilder();
            for (String key : textKeys) {
                String page = arcaneCore$translateText(key);
                if (page == null || page.isEmpty()) {
                    continue;
                }
                page = page.replace("<NL>", "<BR/>");
                if (page.trim().isEmpty()) {
                    continue;
                }
                if (result.length() > 0) {
                    result.append("<BR/>");
                }
                result.append(page);
            }
            return result.toString();
        }

        private static String arcaneCore$translateText(String key) {
            if (key == null || key.trim().isEmpty()) {
                return "";
            }
            String original = key.trim();
            String withoutText = original.endsWith(".text")
                    ? original.substring(0, original.length() - ".text".length()) : original;
            String withoutResearch = withoutText.startsWith("research.")
                    ? withoutText.substring("research.".length()) : withoutText;
            List<String> candidates = new ArrayList<String>();
            arcaneCore$addCandidate(candidates, original);
            arcaneCore$addCandidate(candidates, withoutText);
            arcaneCore$addCandidate(candidates, withoutText + ".text");
            arcaneCore$addCandidate(candidates, withoutResearch);
            arcaneCore$addCandidate(candidates, withoutResearch + ".text");
            if (!withoutResearch.startsWith("astralsorcery.")) {
                arcaneCore$addCandidate(candidates, "astralsorcery.journal." + withoutResearch);
                arcaneCore$addCandidate(candidates, "astralsorcery.journal."
                        + withoutResearch + ".text");
            }
            for (String candidate : candidates) {
                String direct = net.minecraft.util.text.translation.I18n.translateToLocal(candidate);
                if (arcaneCore$isTranslated(candidate, direct)) {
                    return direct;
                }
                // ResearchStage adds Thaumcraft's normal research prefix. Use a
                // plain instance so this fallback cannot recurse into this class.
                ResearchStage translatedStage = new ResearchStage();
                translatedStage.setText(candidate);
                String viaStage = translatedStage.getTextLocalized();
                if (arcaneCore$isTranslated(candidate, viaStage)) {
                    return viaStage;
                }
            }
            return "";
        }

        private static boolean arcaneCore$isTranslated(String key, String value) {
            return value != null && !value.isEmpty()
                    && !value.equals(key) && !value.endsWith(".text")
                    && !value.startsWith("<" + key + ">");
        }

        private static void arcaneCore$addCandidate(List<String> candidates, String candidate) {
            if (candidate != null && !candidate.isEmpty() && !candidates.contains(candidate)) {
                candidates.add(candidate);
            }
        }
    }

    private static List<String> researchRequirementKeys(String key, List<String> parents) {
        List<String> result = new ArrayList<String>();
        if (DISCOVERY_KEY.equals(key)) {
            addResearchRequirement(result, "CELESTIALSCANNING");
            return result;
        }
        if (parents != null) {
            for (String parent : parents) {
                String clean = cleanResearchKey(parent);
                boolean negated = clean.startsWith("!");
                String parentKey = negated ? clean.substring(1) : clean;
                String mapped = mapAstralResearchKey(parentKey);
                if (!mapped.isEmpty()) {
                    String requirement = negated ? "!" + mapped : mapped;
                    if (!result.contains(requirement)) {
                        result.add(requirement);
                    }
                }
            }
        }
        if ("RESEARCHSHRINESNAME".equals(key)) {
            addResearchRequirement(result, SCAN_SHRINE_KEY);
        } else if ("RESEARCHCPAPERNAME".equals(key)) {
            addResearchRequirement(result, SCAN_PAPER_KEY);
        } else if ("RESEARCHMARBLETYPESNAME".equals(key)) {
            addResearchRequirement(result, SCAN_MARBLE_KEY);
        } else if ("RESEARCHORESNAME".equals(key)) {
            addResearchRequirement(result, SCAN_ORE_KEY);
            addResearchRequirement(result, SCAN_SAND_ORE_KEY);
        } else if (STAR_METAL_RESEARCH_KEY.equals(key)) {
            addResearchRequirement(result, SCAN_STAR_METAL_KEY);
        } else if ("RESEARCHWANDNAME".equals(key)) {
            addResearchRequirement(result, CRAFT_WAND_KEY);
        } else if ("RESEARCHALTAR1NAME".equals(key)) {
            addResearchRequirement(result, CRAFT_ALTAR_KEY);
        }
        return result;
    }

    private static String mapAstralResearchKey(String rawKey) {
        String clean = cleanResearchKey(rawKey);
        if (clean.isEmpty()) {
            return "";
        }
        if (ResearchCategories.getResearch(clean) != null) {
            return clean;
        }
        String upper = clean.toUpperCase();
        String[] candidates = new String[]{
                upper,
                "ASTRALSORCERYJOURNALCLUSTER" + upper,
                "ASTRALSORCERYJOURNAL" + upper,
                "RESEARCH" + upper + "NAME"
        };
        for (String candidate : candidates) {
            if (ResearchCategories.getResearch(candidate) != null) {
                return candidate;
            }
        }
        return clean;
    }

    private static void addResearchRequirement(List<String> result, String key) {
        if (key != null && !key.isEmpty() && !result.contains(key)) {
            result.add(key);
        }
    }

    public static String localizedRequirementKey(String researchKey) {
        if (SCAN_SHRINE_KEY.equals(researchKey)) return "arcane_core.astral.scan.shrine";
        if (SCAN_PAPER_KEY.equals(researchKey)) return "arcane_core.astral.scan.constellation_paper";
        if (SCAN_MARBLE_KEY.equals(researchKey)) return "arcane_core.astral.scan.marble";
        if (SCAN_ORE_KEY.equals(researchKey)) return "arcane_core.astral.scan.custom_ore";
        if (SCAN_SAND_ORE_KEY.equals(researchKey)) return "arcane_core.astral.scan.custom_sand_ore";
        if (SCAN_STAR_METAL_KEY.equals(researchKey)) return "arcane_core.astral.scan.star_metal";
        if (CRAFT_WAND_KEY.equals(researchKey)) return "arcane_core.astral.scan.resonating_wand";
        if (CRAFT_ALTAR_KEY.equals(researchKey)) return "arcane_core.astral.scan.altar";
        if (!isGeneratedRequirementKey(researchKey)) {
            // The actual Astral research entry keeps its own localized title;
            // only generated requirement entries use the obtain/craft labels.
            return null;
        }
        String baseKey = arcaneCore$requirementBaseKey(researchKey);
        if (STAR_METAL_ORE_RESEARCH_KEY.equals(baseKey)) {
            return "arcane_core.astral.inventory_requirement.star_metal";
        }
        if (BLOCK_TRANSFORMATION_RESEARCH_KEY.equals(baseKey)) {
            return "arcane_core.astral.inventory_requirement";
        }
        if (isInventoryRequirement(researchKey)
                || CRYSTAL_PROPERTY_RESEARCH_KEY.equals(baseKey)
                || CRYSTAL_GROWTH_RESEARCH_KEY.equals(baseKey)) {
            return "arcane_core.astral.inventory_requirement";
        }
        if (researchKey != null && researchKey.startsWith(CRAFT_REQUIREMENT_PREFIX)) {
            return "arcane_core.astral.craft_requirement";
        }
        return null;
    }

    private static String arcaneCore$requirementBaseKey(String researchKey) {
        if (researchKey == null) {
            return "";
        }
        String key = researchKey.trim();
        if (key.startsWith("research.")) {
            key = key.substring("research.".length());
        }
        if (key.endsWith(".name")) {
            key = key.substring(0, key.length() - ".name".length());
        } else if (key.endsWith(".text")) {
            key = key.substring(0, key.length() - ".text".length());
        }
        if (key.startsWith(INVENTORY_REQUIREMENT_PREFIX)) {
            key = key.substring(INVENTORY_REQUIREMENT_PREFIX.length());
        } else if (key.startsWith(CRAFT_REQUIREMENT_PREFIX)) {
            key = key.substring(CRAFT_REQUIREMENT_PREFIX.length());
        }
        return key;
    }

    public static boolean isInventoryRequirement(String researchKey) {
        return researchKey != null
                && researchKey.startsWith(INVENTORY_REQUIREMENT_PREFIX);
    }

    private static boolean isGeneratedRequirementKey(String researchKey) {
        return researchKey != null
                && (researchKey.startsWith(INVENTORY_REQUIREMENT_PREFIX)
                || researchKey.startsWith(CRAFT_REQUIREMENT_PREFIX)
                || researchKey.startsWith("ARCANECORE_ASTRAL_"));
    }

    public static String localizedRequirementText(String researchKey) {
        String localizedKey = localizedRequirementKey(researchKey);
        if (localizedKey == null) {
            return null;
        }
        String baseKey = arcaneCore$requirementBaseKey(researchKey);
        boolean starMetal = STAR_METAL_ORE_RESEARCH_KEY.equals(baseKey);
        if (starMetal) {
            ItemStack icon = craftRequirementIcon(researchKey);
            if (icon == null || icon.isEmpty()) {
                icon = inventoryRequirementIcon(baseKey);
            }
            if (icon != null && !icon.isEmpty()) {
                return net.minecraft.util.text.translation.I18n.translateToLocalFormatted(
                        localizedKey, icon.getDisplayName());
            }
            return net.minecraft.util.text.translation.I18n.translateToLocal(localizedKey);
        }
        boolean inventory = isInventoryRequirement(researchKey)
                || CRYSTAL_PROPERTY_RESEARCH_KEY.equals(baseKey)
                || CRYSTAL_GROWTH_RESEARCH_KEY.equals(baseKey)
                || BLOCK_TRANSFORMATION_RESEARCH_KEY.equals(baseKey);
        boolean craft = researchKey != null
                && researchKey.startsWith(CRAFT_REQUIREMENT_PREFIX);
        if (inventory || craft) {
            ItemStack icon = craftRequirementIcon(researchKey);
            if ((icon == null || icon.isEmpty()) && inventory) {
                icon = inventoryRequirementIcon(baseKey);
            }
            if (icon != null && !icon.isEmpty()) {
                return net.minecraft.util.text.translation.I18n.translateToLocalFormatted(
                        localizedKey, icon.getDisplayName());
            }
        }
        return net.minecraft.util.text.translation.I18n.translateToLocal(localizedKey);
    }

    private static boolean isInventoryResearchKey(String researchKey) {
        return CRYSTAL_PROPERTY_RESEARCH_KEY.equals(researchKey)
                || CRYSTAL_GROWTH_RESEARCH_KEY.equals(researchKey)
                || STAR_METAL_ORE_RESEARCH_KEY.equals(researchKey)
                || BLOCK_TRANSFORMATION_RESEARCH_KEY.equals(researchKey);
    }

    private static String craftRequirementKey(String researchKey) {
        if (STAR_METAL_ORE_RESEARCH_KEY.equals(researchKey)
                || isInventoryResearchKey(researchKey)) {
            return INVENTORY_REQUIREMENT_PREFIX + researchKey;
        }
        return CRAFT_REQUIREMENT_PREFIX + researchKey;
    }

    private static ItemStack craftRequirementIcon(JsonObject object) {
        ItemStack attunedWand = AstralResearchGate.attunedWandForResearch(
                string(object, "key"));
        if (attunedWand != null && !attunedWand.isEmpty()) {
            return attunedWand;
        }
        if (STAR_METAL_ORE_RESEARCH_KEY.equals(string(object, "key"))) {
            return starMetalIngotStack();
        }
        if (BLOCK_TRANSFORMATION_RESEARCH_KEY.equals(string(object, "key"))) {
            return new ItemStack(Blocks.MAGMA, 1, 0);
        }

        if (CRYSTAL_PROPERTY_RESEARCH_KEY.equals(string(object, "key"))) {
            Item item = Item.getByNameOrId("astralsorcery:itemrockcrystalsimple");
            if (item != null) {
                return new ItemStack(item, 1, 0);
            }
        }
        if (CRYSTAL_GROWTH_RESEARCH_KEY.equals(string(object, "key"))) {
            Item item = Item.getByNameOrId("astralsorcery:itemrockcrystalsimple");
            if (item != null) {
                return new ItemStack(item, 1, 0);
            }
        }
        List<ItemStack> icons = astralResearchIcons(object);
        for (ItemStack icon : icons) {
            if (icon != null && !icon.isEmpty()) {
                if (hasCraftingRecipe(icon)
                        || AstralResearchCraftProgression.hasAstralAltarRecipe(icon)) {
                    return icon.copy();
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean hasCraftingRecipe(ItemStack target) {
        try {
            for (net.minecraft.util.ResourceLocation id
                    : net.minecraft.item.crafting.CraftingManager.REGISTRY.getKeys()) {
                net.minecraft.item.crafting.IRecipe recipe =
                        net.minecraft.item.crafting.CraftingManager.REGISTRY.getObject(id);
                if (recipe == null) {
                    continue;
                }
                ItemStack output = recipe.getRecipeOutput();
                if (output != null && !output.isEmpty()
                        && ItemStack.areItemsEqual(output, target)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // A missing or late recipe registry simply means no craft marker.
        }
        return false;
    }

    private static void registerCraftRequirement(String key, ItemStack icon) {
        if (key == null || icon == null || icon.isEmpty()) {
            return;
        }
        thaumcraft.api.research.ResearchCategory category =
                ResearchCategories.getResearchCategory(CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        ResearchEntry marker = category.research.get(key);
        if (marker == null) {
            marker = new ResearchEntry();
            marker.setKey(key);
            marker.setCategory(CATEGORY);
            marker.setDisplayColumn(0);
            marker.setDisplayRow(0);
            marker.setMeta(new ResearchEntry.EnumResearchMeta[]{ResearchEntry.EnumResearchMeta.HIDDEN});
            ResearchStage[] stages = new ResearchStage[2];
            for (int index = 0; index < stages.length; index++) {
                stages[index] = new AstralResearchStage(new ArrayList<String>());
            }
            marker.setStages(stages);
            category.research.put(key, marker);
        }
        String baseKey = arcaneCore$requirementBaseKey(key);
        boolean starMetal = key.contains(STAR_METAL_ORE_RESEARCH_KEY)
                || STAR_METAL_ORE_RESEARCH_KEY.equals(baseKey);
        String localizedKey = starMetal
                ? "arcane_core.astral.inventory_requirement.star_metal"
                : localizedRequirementKey(key);
        if (localizedKey == null) {
            localizedKey = isInventoryRequirement(key)
                    ? "arcane_core.astral.inventory_requirement"
                    : "arcane_core.astral.craft_requirement";
        }
        // Keep scan requirements on the generic scan format; the item name is
        // supplied by the native ItemStack stored in the generated marker.
        marker.setName(localizedKey);
        // Refresh the icon even when an old helper entry already existed.
        ItemStack displayIcon = starMetal
                ? inventoryRequirementIcon(STAR_METAL_ORE_RESEARCH_KEY)
                : icon;
        if (displayIcon == null || displayIcon.isEmpty()) {
            displayIcon = icon;
        }
        marker.setIcons(new Object[]{displayIcon.copy()});
    }

    private static void addCraftRequirement(ResearchEntry entry, String requirementKey) {
        if (entry == null || requirementKey == null || requirementKey.isEmpty()) {
            return;
        }
        ResearchStage[] stages = entry.getStages();
        if (stages == null || stages.length == 0 || stages[0] == null) {
            return;
        }
        ResearchStage stage = stages[0];
        String[] existing = stage.getResearch();
        List<String> requirements = new ArrayList<String>();
        if (existing != null) {
            for (String requirement : existing) {
                if (requirement != null && !requirement.isEmpty()
                        && !requirements.contains(requirement)) {
                    requirements.add(requirement);
                }
            }
        }
        if (!requirements.contains(requirementKey)) {
            requirements.add(requirementKey);
        }

        // Keep the icon array aligned with the final requirement array. This
        // also repairs entries whose key was changed from craft to inventory
        // after their old icon array had already been cleared.
        String[] existingIcons = stage.getResearchIcon();
        String[] researchIcons = new String[requirements.size()];
        if (existingIcons != null) {
            System.arraycopy(existingIcons, 0, researchIcons, 0,
                    Math.min(existingIcons.length, researchIcons.length));
        }
        for (int index = 0; index < requirements.size(); index++) {
            String requirement = requirements.get(index);
            String requirementBase = arcaneCore$requirementBaseKey(requirement);
            if (requirement != null && (requirement.contains(BLOCK_TRANSFORMATION_RESEARCH_KEY)
                    || requirement.contains(STAR_METAL_ORE_RESEARCH_KEY)
                    || BLOCK_TRANSFORMATION_RESEARCH_KEY.equals(requirementBase)
                    || STAR_METAL_ORE_RESEARCH_KEY.equals(requirementBase))) {
                // GuiResearchPage resolves a null researchIcon through the
                // generated ResearchEntry's ItemStack icon. A resource path
                // cannot encode an item metadata value such as :1.
                researchIcons[index] = null;
            }
        }
        stage.setResearch(requirements.toArray(new String[requirements.size()]));
        stage.setResearchIcon(researchIcons);
    }

    /** Returns the localized item used by a generated craft requirement. */
    public static ItemStack craftRequirementIcon(String requirementKey) {
        if (SCAN_STAR_METAL_KEY.equals(requirementKey)) {
            return starMetalIngotStack();
        }
        if (requirementKey == null
                || (!requirementKey.startsWith(CRAFT_REQUIREMENT_PREFIX)
                && !requirementKey.startsWith(INVENTORY_REQUIREMENT_PREFIX))) {
            return ItemStack.EMPTY;
        }
        ResearchEntry marker = ResearchCategories.getResearch(requirementKey);
        if (marker == null || marker.getIcons() == null) {
            return ItemStack.EMPTY;
        }
        for (Object icon : marker.getIcons()) {
            if (icon instanceof ItemStack && !((ItemStack) icon).isEmpty()) {
                return ((ItemStack) icon).copy();
            }
        }
        return ItemStack.EMPTY;
    }

    private static void normalizeGeneratedRequirements() {
        ResearchCategory category = ResearchCategories.getResearchCategory(CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        ResearchEntry discovery = ResearchCategories.getResearch(DISCOVERY_KEY);
        if (discovery != null) {
            category.research.remove(CRAFT_REQUIREMENT_PREFIX + DISCOVERY_KEY);
            category.research.remove(INVENTORY_REQUIREMENT_PREFIX + DISCOVERY_KEY);
            clearDiscoveryRequirements(discovery);
        }
        normalizeInventoryRequirement(CRYSTAL_PROPERTY_RESEARCH_KEY);
        normalizeInventoryRequirement(CRYSTAL_GROWTH_RESEARCH_KEY);
        normalizeInventoryRequirement(STAR_METAL_ORE_RESEARCH_KEY);
        removeGeneratedRequirement(STAR_METAL_RESEARCH_KEY);
        normalizeInventoryRequirement(BLOCK_TRANSFORMATION_RESEARCH_KEY);
    }

    private static void removeGeneratedRequirement(String researchKey) {
        ResearchCategory category = ResearchCategories.getResearchCategory(CATEGORY);
        if (category == null || category.research == null || researchKey == null) {
            return;
        }
        category.research.remove(INVENTORY_REQUIREMENT_PREFIX + researchKey);
        category.research.remove(CRAFT_REQUIREMENT_PREFIX + researchKey);
        ResearchEntry entry = ResearchCategories.getResearch(researchKey);
        clearCraftRequirement(entry, INVENTORY_REQUIREMENT_PREFIX + researchKey);
        clearCraftRequirement(entry, CRAFT_REQUIREMENT_PREFIX + researchKey);
    }

    private static void normalizeInventoryRequirement(String researchKey) {
        ResearchCategory category = ResearchCategories.getResearchCategory(CATEGORY);
        ResearchEntry entry = ResearchCategories.getResearch(researchKey);
        if (category == null || category.research == null || entry == null) {
            return;
        }
        String oldKey = CRAFT_REQUIREMENT_PREFIX + researchKey;
        String newKey = INVENTORY_REQUIREMENT_PREFIX + researchKey;
        category.research.remove(oldKey);
        category.research.remove(newKey);
        clearCraftRequirement(entry, oldKey);
        clearCraftRequirement(entry, newKey);
        replaceRequirementKey(entry, oldKey, newKey);
        // Always rebuild the row. If the key was already replaced, the old
        // implementation skipped this step and left the row without an icon.
        addCraftRequirement(entry, newKey);
        ItemStack icon = inventoryRequirementIcon(researchKey);
        if (icon != null && !icon.isEmpty()) {
            registerCraftRequirement(newKey, icon);
        }
    }

    private static void normalizeCraftRequirement(String researchKey) {
        ResearchCategory category = ResearchCategories.getResearchCategory(CATEGORY);
        ResearchEntry entry = ResearchCategories.getResearch(researchKey);
        if (category == null || category.research == null || entry == null) {
            return;
        }
        String oldKey = INVENTORY_REQUIREMENT_PREFIX + researchKey;
        String newKey = CRAFT_REQUIREMENT_PREFIX + researchKey;
        category.research.remove(oldKey);
        clearCraftRequirement(entry, oldKey);
        clearCraftRequirement(entry, newKey);
        replaceRequirementKey(entry, oldKey, newKey);
        addCraftRequirement(entry, newKey);
        ItemStack icon = starMetalIngotStack();
        if (icon != null && !icon.isEmpty()) {
            registerCraftRequirement(newKey, icon);
        }
    }

    private static ItemStack inventoryRequirementIcon(String researchKey) {
        String baseKey = arcaneCore$requirementBaseKey(researchKey);
        String itemId = null;
        if (STAR_METAL_ORE_RESEARCH_KEY.equals(baseKey)) {
            return starMetalIngotStack();
        } else if (BLOCK_TRANSFORMATION_RESEARCH_KEY.equals(baseKey)) {
            return new ItemStack(Blocks.MAGMA, 1, 0);
        } else if (CRYSTAL_PROPERTY_RESEARCH_KEY.equals(baseKey)
                || CRYSTAL_GROWTH_RESEARCH_KEY.equals(baseKey)) {
            itemId = "astralsorcery:itemrockcrystalsimple";
        }
        Item item = itemId == null ? null : Item.getByNameOrId(itemId);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, 1, 0);
    }

    private static ItemStack starMetalIngotStack() {
        try {
            return ItemCraftingComponent.MetaType.STARMETAL_INGOT.asStack().copy();
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

    private static void clearDiscoveryRequirements(ResearchEntry entry) {
        if (entry == null || entry.getStages() == null) return;
        ResearchStage[] stages = entry.getStages();
        for (ResearchStage stage : stages) {
            if (stage == null) continue;
            stage.setResearch(new String[0]);
            stage.setResearchIcon(new String[0]);
            stage.setCraft(new Object[0]);
            stage.setCraftReference(new int[0]);
        }
        if (stages.length > 0 && stages[0] != null) {
            stages[0].setResearch(new String[]{"CELESTIALSCANNING"});
            stages[0].setResearchIcon(new String[]{""});
        }
    }

    private static void replaceRequirementKey(ResearchEntry entry, String oldKey, String newKey) {
        if (entry == null || oldKey == null || newKey == null || entry.getStages() == null) {
            return;
        }
        for (ResearchStage stage : entry.getStages()) {
            if (stage == null || stage.getResearch() == null) {
                continue;
            }
            String[] requirements = stage.getResearch();
            boolean changed = false;
            for (int index = 0; index < requirements.length; index++) {
                if (oldKey.equals(requirements[index])) {
                    requirements[index] = newKey;
                    changed = true;
                }
            }
            if (changed) {
                try {
                    java.lang.reflect.Method setter = stage.getClass().getMethod("setResearch", String[].class);
                    setter.invoke(stage, new Object[]{requirements});
                } catch (Throwable ignored) {
                    // The 1.12 API normally exposes the mutable array directly.
                }
            }
        }
    }

    private static boolean hasRequirementKey(ResearchEntry entry, String key) {
        if (entry == null || key == null || entry.getStages() == null) {
            return false;
        }
        for (ResearchStage stage : entry.getStages()) {
            if (stage == null || stage.getResearch() == null) {
                continue;
            }
            for (String requirement : stage.getResearch()) {
                if (key.equals(requirement)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void clearCraftRequirement(ResearchEntry entry, String requirementKey) {
        if (entry == null || requirementKey == null || entry.getStages() == null) return;
        for (ResearchStage stage : entry.getStages()) {
            if (stage == null || stage.getResearch() == null) continue;
            String[] research = stage.getResearch();
            String[] icons = stage.getResearchIcon();
            List<String> keptResearch = new ArrayList<String>();
            List<String> keptIcons = new ArrayList<String>();
            for (int index = 0; index < research.length; index++) {
                if (requirementKey.equals(research[index])) continue;
                keptResearch.add(research[index]);
                keptIcons.add(icons != null && index < icons.length && icons[index] != null
                        ? icons[index] : "");
            }
            stage.setResearch(keptResearch.toArray(new String[keptResearch.size()]));
            stage.setResearchIcon(keptIcons.toArray(new String[keptIcons.size()]));
        }
    }

    private static void registerScanRequirements() {
        registerScanRequirement(SCAN_SHRINE_KEY, "arcane_core.astral.scan.shrine",
                "astralsorcery:blockcollectorcrystal");
        registerScanRequirement(SCAN_PAPER_KEY, "arcane_core.astral.scan.constellation_paper",
                "astralsorcery:itemconstellationpaper");
        registerScanRequirement(SCAN_MARBLE_KEY, "arcane_core.astral.scan.marble",
                "astralsorcery:blockmarble");
        registerScanRequirement(SCAN_ORE_KEY, "arcane_core.astral.scan.custom_ore",
                "astralsorcery:blockcustomore");
        registerScanRequirement(SCAN_SAND_ORE_KEY, "arcane_core.astral.scan.custom_sand_ore",
                "astralsorcery:blockcustomsandore");
        registerScanRequirement(SCAN_STAR_METAL_KEY, "arcane_core.astral.scan.star_metal",
                "astralsorcery:itemcraftingcomponent");
        registerScanRequirement(CRAFT_WAND_KEY, "arcane_core.astral.scan.resonating_wand",
                "astralsorcery:itemwand");
        registerScanRequirement(CRAFT_ALTAR_KEY, "arcane_core.astral.scan.altar",
                "astralsorcery:blockaltar");
    }

    private static void registerScanRequirement(String key, String name, String iconName) {
        if (ResearchCategories.getResearch(key) != null) {
            return;
        }
        Object[] icons = itemRequirements(iconName);
        if (icons.length == 0 || !(icons[0] instanceof ItemStack)) {
            return;
        }
        ResearchEntry entry = new ResearchEntry();
        entry.setKey(key);
        entry.setCategory(CATEGORY);
        entry.setName(name);
        // These entries exist only so the native research page can render the
        // requirement icons and track the custom scan/craft actions.  Keeping
        // them at an extreme off-map coordinate changes the browser's map
        // bounds and compresses the actual Astral research tree into a clump.
        // Hide them and keep them at the root coordinate instead.
        entry.setDisplayColumn(0);
        entry.setDisplayRow(0);
        entry.setMeta(new ResearchEntry.EnumResearchMeta[]{ResearchEntry.EnumResearchMeta.HIDDEN});
        ItemStack scanIcon = ((ItemStack) icons[0]).copy();
        if (SCAN_STAR_METAL_KEY.equals(key)) {
            scanIcon = starMetalIngotStack();
            if (scanIcon.isEmpty()) {
                return;
            }
        }
        entry.setIcons(new Object[]{scanIcon.copy()});
        ResearchStage[] stages = new ResearchStage[2];
        for (int index = 0; index < stages.length; index++) {
            stages[index] = new AstralResearchStage(new ArrayList<String>());
        }
        entry.setStages(stages);
        ResearchCategories.getResearchCategory(CATEGORY).research.put(key, entry);
        if (!CRAFT_WAND_KEY.equals(key) && !CRAFT_ALTAR_KEY.equals(key)) {
            registerNativeScan(key, iconName, scanIcon);
        }
    }

    private static void registerNativeScan(String researchKey, String registryName, ItemStack scanIcon) {
        try {
            Block block = Block.getBlockFromName(registryName);
            if (block != null) {
                ScanningManager.addScannableThing(new ScanBlock(researchKey, block));
            } else if (scanIcon != null && !scanIcon.isEmpty()) {
                ScanningManager.addScannableThing(new ScanItem(researchKey, scanIcon.copy()));
            }
        } catch (Throwable error) {
            System.err.println("[Arcane Core] Failed to register native scan "
                    + researchKey + ": " + error.getMessage());
        }
    }

    private static void applyRequirements(String key, ResearchStage stage) {
        // Scan and craft actions are displayed as research requirements below.
        // They intentionally do not use native obtain/craft submission checks.
    }

    private static void setCraftRequirements(ResearchStage stage, Object[] requirements) {
        stage.setCraft(requirements);
        stage.setCraftReference(new int[requirements == null ? 0 : requirements.length]);
    }

    private static Object[] itemRequirements(String... registryNames) {
        List<Object> result = new ArrayList<Object>();
        for (String registryName : registryNames) {
            Item item = Item.getByNameOrId(registryName);
            if (item == null) {
                net.minecraft.block.Block block = net.minecraft.block.Block.getBlockFromName(registryName);
                if (block != null) {
                    item = Item.getItemFromBlock(block);
                }
            }
            if (item != null) {
                result.add(new ItemStack(item, 1, 0));
            }
        }
        return result.toArray(new Object[result.size()]);
    }

    private static String cleanResearchKey(String rawKey) {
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

    private static JsonObject readRoot() throws Exception {
        InputStream stream = AstralResearchCategoryRegistration.class.getResourceAsStream(DATA_PATH);
        if (stream == null) {
            return null;
        }
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonElement parsed = new JsonParser().parse(reader);
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        }
    }

    private static Object[] entryIcons(JsonObject object) {
        if (DISCOVERY_KEY.equals(string(object, "key"))) {
            ItemStack fallback = defaultEntryIconStack();
            return fallback.isEmpty() ? new Object[0] : new Object[]{fallback};
        }
        List<ItemStack> astralIcons = astralResearchIcons(object);
        if (!astralIcons.isEmpty()) {
            return astralIcons.toArray(new Object[astralIcons.size()]);
        }
        ItemStack configured = configuredIconStack(object);
        if (!configured.isEmpty()) {
            return new Object[]{configured};
        }
        ItemStack fallback = defaultEntryIconStack();
        return fallback.isEmpty() ? new Object[0] : new Object[]{fallback};
    }

    private static ItemStack defaultEntryIconStack() {
        Item item = Item.getByNameOrId(DEFAULT_ENTRY_ICON);
        if (item == null) {
            // Keep imported entries visible if the optional packaged Astral
            // item is unavailable; Astral Sorcery itself is always present.
            item = Item.getByNameOrId("astralsorcery:itemconstellationpaper");
        }
        return item == null ? ItemStack.EMPTY : new ItemStack(item, 1, 0);
    }

    /** Resolves the same item icon(s) that Astral Sorcery's journal uses for this node. */
    private static List<ItemStack> astralResearchIcons(JsonObject object) {
        List<ItemStack> result = new ArrayList<ItemStack>();
        if (DISCOVERY_KEY.equals(string(object, "key"))) {
            return result;
        }
        String nodeName = astralResearchName(object);
        if (nodeName == null) {
            return result;
        }
        try {
            ResearchNode node = ResearchProgression.findNode(nodeName);
            if (node == null || node.getRenderType() != ResearchNode.RenderType.ITEMSTACK) {
                return result;
            }
            for (int index = 0; index < 64; index++) {
                ItemStack stack = node.getRenderItemStack(index * 40L);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                boolean alreadySeen = false;
                for (ItemStack known : result) {
                    if (ItemStack.areItemStacksEqual(known, stack)) {
                        alreadySeen = true;
                        break;
                    }
                }
                if (alreadySeen) {
                    break;
                }
                result.add(stack.copy());
            }
        } catch (Throwable error) {
            System.err.println("[Arcane Core] Failed to resolve Astral journal icon for "
                    + nodeName + ": " + error.getMessage());
        }
        return result;
    }

    private static String astralResearchName(JsonObject object) {
        String name = string(object, "name");
        if (name != null && name.startsWith("research.") && name.endsWith(".name")) {
            return name.substring("research.".length(), name.length() - ".name".length());
        }
        String journalPrefix = "astralsorcery.journal.";
        if (name != null && name.startsWith(journalPrefix) && name.endsWith(".name")) {
            String simpleName = name.substring(journalPrefix.length(), name.length() - ".name".length());
            if (!simpleName.startsWith("cluster.")) {
                return simpleName.toUpperCase();
            }
        }
        String clusterPrefix = "astralsorcery.journal.cluster.";
        if (name != null && name.startsWith(clusterPrefix) && name.endsWith(".name")) {
            return name.substring(clusterPrefix.length(), name.length() - ".name".length()).toUpperCase();
        }
        return null;
    }

    private static ItemStack configuredIconStack(JsonObject object) {
        String icon = null;
        JsonArray icons = object.getAsJsonArray("icons");
        if (icons != null) {
            for (JsonElement value : icons) {
                if (value != null && value.isJsonPrimitive()) {
                    icon = value.getAsString();
                    if (icon != null && !icon.trim().isEmpty()) {
                        break;
                    }
                }
            }
        }
        if (icon == null || icon.trim().isEmpty()) {
            icon = DEFAULT_ENTRY_ICON;
        }
        String registry = icon.trim();
        int metadata = 0;
        String[] parts = registry.split(":");
        if (parts.length == 1) {
            registry = "astralsorcery:" + registry;
        } else if (parts.length >= 3) {
            registry = parts[0] + ":" + parts[1];
            try {
                metadata = Integer.parseInt(parts[2]);
            } catch (NumberFormatException ignored) {
                metadata = 0;
            }
        }
        Item item = Item.getByNameOrId(registry);
        if (item == null) {
            item = Item.getByNameOrId(DEFAULT_ENTRY_ICON);
        }
        return item == null ? ItemStack.EMPTY : new ItemStack(item, 1, metadata);
    }

    private static String string(JsonObject object, String name) {
        JsonElement value = object.get(name);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    private static List<String> strings(JsonElement value) {
        List<String> result = new ArrayList<String>();
        if (value != null && value.isJsonArray()) {
            for (JsonElement element : value.getAsJsonArray()) {
                if (element != null && element.isJsonPrimitive()) {
                    result.add(element.getAsString());
                }
            }
        }
        return result;
    }

    private static ResearchEntry.EnumResearchMeta[] meta(JsonElement value) {
        List<ResearchEntry.EnumResearchMeta> result =
                new ArrayList<ResearchEntry.EnumResearchMeta>();
        if (value != null && value.isJsonArray()) {
            for (JsonElement element : value.getAsJsonArray()) {
                if (element == null || !element.isJsonPrimitive()) {
                    continue;
                }
                try {
                    String metaName = element.getAsString();
                    // Astral Sorcery's HIDDEN flag means hidden in its own journal.
                    // Thaumcraft's HIDDEN flag removes the tile from this browser,
                    // which made most imported Astral research appear blank.
                    if ("HIDDEN".equalsIgnoreCase(metaName)) {
                        continue;
                    }
                    result.add(ResearchEntry.EnumResearchMeta.valueOf(
                            metaName.toUpperCase()));
                } catch (IllegalArgumentException ignored) {
                    // Ignore metadata from Astral Sorcery that Thaumcraft does not have.
                }
            }
        }
        return result.toArray(new ResearchEntry.EnumResearchMeta[result.size()]);
    }

    private static int[] ints(JsonElement value) {
        if (value != null && value.isJsonArray() && value.getAsJsonArray().size() >= 2) {
            return new int[]{value.getAsJsonArray().get(0).getAsInt(), value.getAsJsonArray().get(1).getAsInt()};
        }
        if (value != null && value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            JsonElement x = object.has("x") ? object.get("x")
                    : (object.has("column") ? object.get("column") : object.get("posX"));
            JsonElement y = object.has("y") ? object.get("y")
                    : (object.has("row") ? object.get("row") : object.get("posY"));
            if (x != null && y != null && x.isJsonPrimitive() && y.isJsonPrimitive()) {
                return new int[]{x.getAsInt(), y.getAsInt()};
            }
        }
        return new int[]{0, 0};
    }


    /** Re-applies the imported Astral entries after AstralSorcery has finished registering them. */
    public static void repairExistingAstralResearch() {
        repairResearchEntries();
    }

    public static void sanitizeDiscoveryRequirements() {
        ResearchCategory category = ResearchCategories.getResearchCategory(CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        ResearchEntry discovery = category.research.get(DISCOVERY_KEY);
        if (discovery != null) {
            clearDiscoveryRequirements(discovery);
        }
        category.research.remove(CRAFT_REQUIREMENT_PREFIX + DISCOVERY_KEY);
        category.research.remove(INVENTORY_REQUIREMENT_PREFIX + DISCOVERY_KEY);
    }
}
