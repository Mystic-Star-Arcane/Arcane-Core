package com.arcanecore.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class ArcaneCoreConfig {
    private static final String MOD_ID = "arcane_core";
    private static final String[] KEYS = {"reception_coil_1", "reception_coil_2", "reception_coil_3", "parallel_1", "parallel_2", "parallel_3"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, AugmentDefinition> DEFINITIONS = new LinkedHashMap<String, AugmentDefinition>();
    private static final Map<Item, String> MODELS = new IdentityHashMap<Item, String>();
    private static File directory;
    private static boolean loaded;
    private ArcaneCoreConfig() { }
    public static synchronized void load(File suggested) {
        if (loaded) return;
        File parent = suggested == null ? new File("config") : suggested.getAbsoluteFile().getParentFile();
        if (parent == null) parent = new File("config");
        directory = new File(parent, MOD_ID);
        if (!directory.exists() && !directory.mkdirs()) throw new IllegalStateException("Cannot create " + directory);
        Configuration general = new Configuration(new File(directory, "general.cfg"));
        general.load();
        general.get("General", "ConfigVersion", 1, "Arcane Core JSON configuration version.").getInt();
        if (general.hasChanged()) general.save();
        Configuration legacy = null;
        if (suggested != null && suggested.isFile()) { legacy = new Configuration(suggested); legacy.load(); }
        for (String key : KEYS) loadDefinition(key, legacy);
        loaded = true;
    }
    public static AugmentDefinition definition(String key) { return DEFINITIONS.get(key); }
    public static ResourceLocation registryName(AugmentDefinition d) { return d.registryName.indexOf(':') >= 0 ? new ResourceLocation(d.registryName) : new ResourceLocation(MOD_ID, d.registryName); }
    public static void bindModel(Item item, AugmentDefinition d) { MODELS.put(item, d.model); }
    public static ResourceLocation modelResource(Item item) { String path = MODELS.get(item); if (path == null || path.isEmpty()) path = item.getRegistryName().toString(); return path.indexOf(':') >= 0 ? new ResourceLocation(path) : new ResourceLocation(MOD_ID, path); }
    private static void loadDefinition(String key, Configuration legacy) {
        AugmentDefinition fallback = defaults(key);
        File file = new File(directory, key + ".json");
        boolean created = !file.isFile();
        if (created) copyBundled(file, key, fallback);
        AugmentDefinition value;
        JsonObject json;
        boolean rewrite = false;
        try { json = readJson(file); value = GSON.fromJson(json, AugmentDefinition.class); if (value == null) { value = fallback; rewrite = true; } }
        catch (Exception e) { json = new JsonObject(); value = fallback; rewrite = true; }
        merge(value, fallback, json);
        if (created && legacy != null && "reception_coil".equals(value.type)) { applyLegacy(value, legacy); rewrite = true; }
        normalize(value, fallback);
        if (created || rewrite) writeJson(file, value);
        DEFINITIONS.put(key, value);
    }
    private static JsonObject readJson(File file) throws IOException { Reader r = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8); try { return new JsonParser().parse(r).getAsJsonObject(); } finally { r.close(); } }
    private static void merge(AugmentDefinition v, AugmentDefinition f, JsonObject j) {
        if (!j.has("enabled")) v.enabled=f.enabled; if (!j.has("type")) v.type=f.type; if (!j.has("registryName")) v.registryName=f.registryName; if (!j.has("unlocalizedName")) v.unlocalizedName=f.unlocalizedName; if (!j.has("augmentIdentifier")) v.augmentIdentifier=f.augmentIdentifier; if (!j.has("model")) v.model=f.model; if (!j.has("texture")) v.texture=f.texture; if (!j.has("tier")) v.tier=f.tier; if (!j.has("powerFormula")) v.powerFormula=f.powerFormula; if (!j.has("powerValue")) v.powerValue=f.powerValue; if (!j.has("energyFormula")) v.energyFormula=f.energyFormula; if (!j.has("energyValue")) v.energyValue=f.energyValue; if (!j.has("parallel")) v.parallel=f.parallel;
    }
    private static void normalize(AugmentDefinition v, AugmentDefinition f) { if (v.type==null||v.type.isEmpty())v.type=f.type; if(v.registryName==null||v.registryName.isEmpty())v.registryName=f.registryName; if(v.unlocalizedName==null||v.unlocalizedName.isEmpty())v.unlocalizedName=f.unlocalizedName; if(v.augmentIdentifier==null||v.augmentIdentifier.isEmpty())v.augmentIdentifier=f.augmentIdentifier; if(v.model==null||v.model.isEmpty())v.model=f.model; if(v.texture==null||v.texture.isEmpty())v.texture=f.texture; v.tier=Math.max(1,Math.min(3,v.tier)); v.powerFormula=formula(v.powerFormula,f.powerFormula); v.energyFormula=formula(v.energyFormula,f.energyFormula); v.parallel=Math.max(0,v.parallel); }
    private static String formula(String s,String f){if(s==null)return f;s=s.trim().toLowerCase(Locale.ROOT);return "x*".equals(s)||"x+".equals(s)?s:f;}
    private static void applyLegacy(AugmentDefinition v, Configuration c){int t=v.tier;v.powerFormula=c.get("ReceptionCoils","PowerFormulaLevel"+t,v.powerFormula).getString();v.powerValue=c.get("ReceptionCoils","PowerValueLevel"+t,v.powerValue).getDouble();v.energyFormula=c.get("ReceptionCoils","EnergyFormulaLevel"+t,v.energyFormula).getString();v.energyValue=c.get("ReceptionCoils","EnergyValueLevel"+t,v.energyValue).getDouble();}
    private static void copyBundled(File target,String key,AugmentDefinition fallback){String resource="/config/arcane_core/"+key+".json";InputStream in=AugmentDefinition.class.getResourceAsStream(resource);if(in!=null){try{Files.copy(in,target.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);return;}catch(IOException ignored){}finally{try{in.close();}catch(IOException ignored){}}}writeJson(target,fallback);}
    private static void writeJson(File file,AugmentDefinition value){try{Writer w=new OutputStreamWriter(new FileOutputStream(file),StandardCharsets.UTF_8);try{GSON.toJson(value,w);}finally{w.close();}}catch(IOException e){throw new IllegalStateException("Cannot write "+file,e);}}
    private static AugmentDefinition defaults(String key){AugmentDefinition d=new AugmentDefinition();boolean p=key.startsWith("parallel_");int t=Integer.parseInt(key.substring(key.length()-1));d.type=p?"parallel":"reception_coil";d.tier=t;d.registryName=p?"augment_parallel_"+t:"augment_auxiliary_reception_coil_"+t;d.unlocalizedName=d.registryName;d.augmentIdentifier=p?"arcane_core_parallel_"+t:"arcane_core_reception_coil_"+t;d.model=d.registryName;d.texture=d.registryName;if(p)d.parallel=new int[]{1,7,15}[t-1];else{d.powerFormula=new String[]{"x+","x+","x*"}[t-1];d.powerValue=new double[]{1.5D,2.0D,3.0D}[t-1];d.energyFormula="x*";d.energyValue=new double[]{15D,40D,90D}[t-1];}return d;}
}
