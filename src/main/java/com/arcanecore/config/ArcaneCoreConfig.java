package com.arcanecore.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Loads one JSON collection per augment type from config/arcane_core. */
public final class ArcaneCoreConfig {
    private static final String MOD_ID = "arcane_core";
    private static final String[] GROUPS = {"reception_coil", "parallel"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, List<AugmentDefinition>> DEFINITIONS =
            new LinkedHashMap<String, List<AugmentDefinition>>();
    private static final Map<Item, String> MODEL_PATHS = new IdentityHashMap<Item, String>();
    private static File configDirectory;
    private static boolean loaded;

    private ArcaneCoreConfig() {
    }

    public static synchronized void load(File suggestedConfigurationFile) {
        if (loaded) {
            return;
        }
        File parent = suggestedConfigurationFile == null
                ? new File("config")
                : suggestedConfigurationFile.getAbsoluteFile().getParentFile();
        if (parent == null) {
            parent = new File("config");
        }
        configDirectory = new File(parent, MOD_ID);
        if (!configDirectory.exists() && !configDirectory.mkdirs()) {
            throw new IllegalStateException("Cannot create Arcane Core config directory: " + configDirectory);
        }

        Configuration general = new Configuration(new File(configDirectory, "general.cfg"));
        general.load();
        general.get("General", "ConfigVersion", 2,
                "Version of the Arcane Core JSON configuration layout.").getInt();
        if (general.hasChanged()) {
            general.save();
        }

        Configuration legacy = loadLegacyConfiguration(suggestedConfigurationFile);
        for (String group : GROUPS) {
            loadGroup(group, legacy);
        }
        loaded = true;
    }

    public static List<AugmentDefinition> definitions(String group) {
        List<AugmentDefinition> definitions = DEFINITIONS.get(group);
        return definitions == null ? Collections.<AugmentDefinition>emptyList() : definitions;
    }

    public static List<AugmentDefinition> receptionCoils() {
        return definitions("reception_coil");
    }

    public static List<AugmentDefinition> parallelAugments() {
        return definitions("parallel");
    }

    public static ResourceLocation registryName(AugmentDefinition definition) {
        String value = definition.registryName;
        return value.indexOf(':') >= 0
                ? new ResourceLocation(value)
                : new ResourceLocation(MOD_ID, value);
    }

    public static void bindModel(Item item, AugmentDefinition definition) {
        MODEL_PATHS.put(item, definition.model);
    }

    public static ResourceLocation modelResource(Item item) {
        String model = MODEL_PATHS.get(item);
        if (model == null || model.isEmpty()) {
            model = item.getRegistryName().toString();
        }
        return model.indexOf(':') >= 0
                ? new ResourceLocation(model)
                : new ResourceLocation(MOD_ID, model);
    }

    private static Configuration loadLegacyConfiguration(File suggestedConfigurationFile) {
        if (suggestedConfigurationFile == null || !suggestedConfigurationFile.isFile()) {
            return null;
        }
        try {
            File newGeneral = new File(configDirectory, "general.cfg");
            if (suggestedConfigurationFile.getCanonicalFile().equals(newGeneral.getCanonicalFile())) {
                return null;
            }
        } catch (IOException ignored) {
            // Reading the legacy file is still safe if canonicalization fails.
        }
        Configuration legacy = new Configuration(suggestedConfigurationFile);
        legacy.load();
        return legacy;
    }

    private static void loadGroup(String group, Configuration legacy) {
        File file = new File(configDirectory, group + ".json");
        DefinitionFile definitionFile = null;
        boolean created = !file.isFile();
        boolean migratedOldJson = false;

        if (created) {
            definitionFile = readOldPerTierFiles(group);
            migratedOldJson = definitionFile != null;
            if (definitionFile == null) {
                copyBundledFile(file, group);
                definitionFile = readDefinitionFile(file);
            }
            if (definitionFile == null) {
                definitionFile = defaultFile(group);
            }
        } else {
            definitionFile = readDefinitionFile(file);
            if (definitionFile == null) {
                definitionFile = defaultFile(group);
            }
        }

        normalizeFile(definitionFile, group);
        if (created && !migratedOldJson && "reception_coil".equals(group) && legacy != null) {
            applyLegacyReceptionValues(definitionFile.items, legacy);
        }
        if (created || migratedOldJson) {
            writeDefinitionFile(file, definitionFile);
        }

        if (!definitionFile.enabled) {
            DEFINITIONS.put(group, Collections.<AugmentDefinition>emptyList());
        } else {
            DEFINITIONS.put(group, Collections.unmodifiableList(
                    new ArrayList<AugmentDefinition>(definitionFile.items)));
        }
    }

    private static DefinitionFile readDefinitionFile(File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        try (Reader reader = new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonElement element = new JsonParser().parse(reader);
            if (element.isJsonObject()) {
                JsonObject object = element.getAsJsonObject();
                if (object.has("items")) {
                    return GSON.fromJson(object, DefinitionFile.class);
                }
                DefinitionFile single = new DefinitionFile();
                single.items.add(GSON.fromJson(object, AugmentDefinition.class));
                return single;
            }
            if (element.isJsonArray()) {
                DefinitionFile array = new DefinitionFile();
                for (JsonElement child : element.getAsJsonArray()) {
                    array.items.add(GSON.fromJson(child, AugmentDefinition.class));
                }
                return array;
            }
        } catch (Exception ignored) {
            // Invalid JSON is replaced with the bundled/default definition.
        }
        return null;
    }

    private static DefinitionFile readOldPerTierFiles(String group) {
        DefinitionFile migrated = new DefinitionFile();
        for (int tier = 1; tier <= 64; tier++) {
            File oldFile = new File(configDirectory, group + "_" + tier + ".json");
            DefinitionFile old = readDefinitionFile(oldFile);
            if (old != null) {
                migrated.items.addAll(old.items);
            }
        }
        return migrated.items.isEmpty() ? null : migrated;
    }

    private static void copyBundledFile(File target, String group) {
        String resource = "/config/arcane_core/" + group + ".json";
        try (InputStream input = ArcaneCoreConfig.class.getResourceAsStream(resource)) {
            if (input != null) {
                Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {
            // The caller will use code defaults if the bundled file is unavailable.
        }
    }

    private static void writeDefinitionFile(File file, DefinitionFile definitionFile) {
        try (Writer writer = new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8)) {
            GSON.toJson(definitionFile, writer);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot write Arcane Core JSON: " + file, exception);
        }
    }

    private static void normalizeFile(DefinitionFile file, String group) {
        if (file.items == null) {
            file.items = new ArrayList<AugmentDefinition>();
        }
        List<AugmentDefinition> normalized = new ArrayList<AugmentDefinition>();
        int index = 0;
        for (AugmentDefinition definition : file.items) {
            if (definition == null) {
                continue;
            }
            int fallbackTier = index + 1;
            AugmentDefinition fallback = defaultDefinition(group, fallbackTier);
            if (definition.type == null || definition.type.isEmpty()) definition.type = group;
            if (definition.registryName == null || definition.registryName.isEmpty()) definition.registryName = fallback.registryName;
            if (definition.unlocalizedName == null || definition.unlocalizedName.isEmpty()) definition.unlocalizedName = definition.registryName;
            if (definition.augmentIdentifier == null || definition.augmentIdentifier.isEmpty()) definition.augmentIdentifier = fallback.augmentIdentifier;
            if (definition.model == null || definition.model.isEmpty()) definition.model = definition.registryName;
            if (definition.texture == null || definition.texture.isEmpty()) definition.texture = definition.model;
            if (definition.tier <= 0) definition.tier = fallbackTier;
            if (definition.powerFormula == null || definition.powerFormula.isEmpty()) definition.powerFormula = fallback.powerFormula;
            if (definition.energyFormula == null || definition.energyFormula.isEmpty()) definition.energyFormula = fallback.energyFormula;
            definition.powerFormula = normalizeFormula(definition.powerFormula, fallback.powerFormula);
            definition.energyFormula = normalizeFormula(definition.energyFormula, fallback.energyFormula);
            definition.parallel = Math.max(0, definition.parallel);
            normalized.add(definition);
            index++;
        }
        file.items = normalized;
    }

    private static String normalizeFormula(String formula, String fallback) {
        String value = formula == null ? "" : formula.trim().toLowerCase(Locale.ROOT);
        return "x*".equals(value) || "x+".equals(value) ? value : fallback;
    }

    private static void applyLegacyReceptionValues(List<AugmentDefinition> definitions,
                                                   Configuration legacy) {
        for (AugmentDefinition definition : definitions) {
            int tier = definition.tier;
            definition.powerFormula = legacy.get("ReceptionCoils", "PowerFormulaLevel" + tier,
                    definition.powerFormula).getString();
            definition.powerValue = legacy.get("ReceptionCoils", "PowerValueLevel" + tier,
                    definition.powerValue).getDouble();
            definition.energyFormula = legacy.get("ReceptionCoils", "EnergyFormulaLevel" + tier,
                    definition.energyFormula).getString();
            definition.energyValue = legacy.get("ReceptionCoils", "EnergyValueLevel" + tier,
                    definition.energyValue).getDouble();
        }
    }

    private static DefinitionFile defaultFile(String group) {
        DefinitionFile result = new DefinitionFile();
        result.type = group;
        for (int tier = 1; tier <= 3; tier++) {
            result.items.add(defaultDefinition(group, tier));
        }
        return result;
    }

    private static AugmentDefinition defaultDefinition(String group, int tier) {
        AugmentDefinition result = new AugmentDefinition();
        result.type = group;
        result.tier = tier;
        result.registryName = "parallel".equals(group)
                ? "augment_parallel_" + tier
                : "augment_auxiliary_reception_coil_" + tier;
        result.unlocalizedName = result.registryName;
        result.augmentIdentifier = "parallel".equals(group)
                ? "arcane_core_parallel_" + tier
                : "arcane_core_reception_coil_" + tier;
        result.model = result.registryName;
        result.texture = result.registryName;
        if ("parallel".equals(group)) {
            result.parallel = tier == 1 ? 1 : tier == 2 ? 7 : tier == 3 ? 15 : 0;
        } else {
            result.powerFormula = tier == 3 ? "x*" : "x+";
            result.powerValue = tier == 1 ? 1.5D : tier == 2 ? 2.0D : 3.0D;
            result.energyFormula = "x*";
            result.energyValue = tier == 1 ? 15.0D : tier == 2 ? 40.0D : 90.0D;
        }
        return result;
    }

    private static final class DefinitionFile {
        private boolean enabled = true;
        private String type = "";
        private List<AugmentDefinition> items = new ArrayList<AugmentDefinition>();
    }
}
