package com.arcanecore.compat.astralsorcery;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import hellfirepvp.astralsorcery.common.data.research.ResearchNode;
import hellfirepvp.astralsorcery.common.data.research.ResearchProgression;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchEntry;
import thaumcraft.api.research.ResearchStage;

/** Registers the test Astral Sorcery data in Thaumcraft's native research browser. */
public final class AstralResearchCategoryRegistration {
    public static final String CATEGORY = "ASTRALSORCERY";
    public static final String DISCOVERY_KEY = "ASTRALSORCERYJOURNALCLUSTERDISCOVERYNAME";
    private static final String DATA_PATH = "/assets/arcane_core/astralsorcery.json";
    private static final ResourceLocation CATEGORY_ICON = new ResourceLocation(
            "astralsorcery", "textures/items/tome_astral.png");
    private static final ResourceLocation CATEGORY_BACKGROUND = new ResourceLocation(
            "astralsorcery", "textures/gui/guiresbg.png");
    private static final String DEFAULT_ENTRY_ICON = "packagedastral:constellation_focus";
    private static boolean registered;

    private AstralResearchCategoryRegistration() {
    }

    public static void register() {
        if (registered || !Loader.isModLoaded("astralsorcery")) {
            return;
        }
        System.out.println("[Arcane Core] ASTRAL_REGISTER_BEGIN");
        try {
            if (ResearchCategories.researchCategories.containsKey(CATEGORY)) {
                registered = true;
                return;
            }
            ResearchCategories.registerCategory(CATEGORY, "CELESTIALSCANNING", new AspectList(),
                    CATEGORY_ICON, CATEGORY_BACKGROUND);
            JsonObject root = readRoot();
            if (root != null) {
                JsonArray entries = root.getAsJsonArray("entries");
                if (entries != null) {
                    registerEntries(entries);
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
        List<String> parents = strings(object.get("parents"));
        if (!parents.isEmpty()) {
            entry.setParents(parents.toArray(new String[parents.size()]));
        }
        List<String> siblings = strings(object.get("siblings"));
        if (!siblings.isEmpty()) {
            entry.setSiblings(siblings.toArray(new String[siblings.size()]));
        }
        entry.setMeta(meta(object.get("meta")));
        ResearchStage[] stages = stages(object.get("stages"), key, parents);
        if (stages.length > 0) {
            entry.setStages(stages);
        }
        ResearchCategories.getResearchCategory(CATEGORY).research.put(key, entry);
    }

    private static ResearchStage[] stages(JsonElement value, String key, List<String> parents) throws Exception {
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
        addTextKey(textKeys, requirementTextKey(key));

        // The runtime always exposes three states: unavailable, started and
        // unlocked. The custom server logic completes the entry directly.
        ResearchStage[] result = new ResearchStage[3];
        for (int index = 0; index < result.length; index++) {
            result[index] = new AstralResearchStage(textKeys);
        }
        if (parents != null && !parents.isEmpty()) {
            List<String> visibleParents = new ArrayList<String>();
            for (String parent : parents) {
                String clean = cleanResearchKey(parent);
if (!clean.isEmpty() && !clean.startsWith("!")
                        && !visibleParents.contains(clean)
                        && ResearchCategories.getResearch(clean) != null) {
                    visibleParents.add(clean);
                }
            }
            if (!visibleParents.isEmpty()) {
                String[] parentKeys = visibleParents.toArray(new String[visibleParents.size()]);
                result[0].setResearch(parentKeys);
                result[1].setResearch(parentKeys);
                result[0].setResearchIcon(new String[parentKeys.length]);
                result[1].setResearchIcon(new String[parentKeys.length]);
            }
        }
        applyRequirements(key, result[0]);
        applyRequirements(key, result[1]);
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
                ResearchStage translated = new ResearchStage();
                translated.setText(key);
                String page = translated.getTextLocalized();
                if (page == null || page.isEmpty() || page.equals(key)) {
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
    }

    private static String requirementTextKey(String key) {
        if ("ASTRALSORCERYJOURNALCLUSTERDISCOVERYNAME".equals(key)) return "arcane_core.astral.requirement.discovery";
        if ("RESEARCHSHRINESNAME".equals(key)) return "arcane_core.astral.requirement.shrines";
        if ("RESEARCHCPAPERNAME".equals(key)) return "arcane_core.astral.requirement.constellation_paper";
        if ("RESEARCHMARBLETYPESNAME".equals(key)) return "arcane_core.astral.requirement.marble";
        if ("RESEARCHSOOTYMARBLENAME".equals(key)) return "arcane_core.astral.requirement.sooty_marble";
        if ("RESEARCHORESNAME".equals(key)) return "arcane_core.astral.requirement.ores";
        if ("RESEARCHWANDNAME".equals(key)) return "arcane_core.astral.requirement.wand";
        if ("RESEARCHALTAR1NAME".equals(key)) return "arcane_core.astral.requirement.altar";
        return null;
    }

    private static void applyRequirements(String key, ResearchStage stage) {
        if (stage == null) {
            return;
        }
        if ("RESEARCHSHRINESNAME".equals(key)) {
            // A collector crystal is the visual marker for an Ancient Shrine;
            // the server-side structure check remains the actual condition.
            stage.setObtain(itemRequirements("astralsorcery:blockcollectorcrystal"));
        } else if ("RESEARCHCPAPERNAME".equals(key)) {
            stage.setObtain(itemRequirements("astralsorcery:itemconstellationpaper"));
        } else if ("RESEARCHMARBLETYPESNAME".equals(key)) {
            stage.setObtain(itemRequirements("astralsorcery:blockmarble"));
        } else if ("RESEARCHORESNAME".equals(key)) {
            stage.setObtain(itemRequirements(
                    "astralsorcery:blockcustomore", "astralsorcery:blockcustomsandore"));
        } else if ("RESEARCHWANDNAME".equals(key)) {
            setCraftRequirements(stage, itemRequirements("astralsorcery:itemwand"));
        } else if ("RESEARCHALTAR1NAME".equals(key)) {
            setCraftRequirements(stage, itemRequirements("astralsorcery:blockaltar"));
        } else if ("RESEARCHSOOTYMARBLENAME".equals(key)) {
            stage.setResearch(new String[]{"RESEARCHMARBLETYPESNAME"});
            stage.setResearchIcon(new String[]{"astralsorcery:blockmarble"});
        }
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
        List<ItemStack> astralIcons = astralResearchIcons(object);
        if (!astralIcons.isEmpty()) {
            return astralIcons.toArray(new Object[astralIcons.size()]);
        }
        return new Object[]{configuredIconStack(object)};
    }

    /** Resolves the same item icon(s) that Astral Sorcery's journal uses for this node. */
    private static List<ItemStack> astralResearchIcons(JsonObject object) {
        List<ItemStack> result = new ArrayList<ItemStack>();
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
                    break;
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
                    result.add(ResearchEntry.EnumResearchMeta.valueOf(
                            element.getAsString().toUpperCase()));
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
        return new int[]{0, 0};
    }
}
