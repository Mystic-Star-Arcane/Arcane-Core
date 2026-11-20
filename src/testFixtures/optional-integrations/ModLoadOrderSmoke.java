import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.ModAPIManager;
import net.minecraftforge.fml.common.discovery.ASMDataTable;
import net.minecraftforge.fml.common.toposort.ModSorter;
import net.minecraftforge.fml.common.versioning.ArtifactVersion;
import net.minecraftforge.fml.common.versioning.DefaultArtifactVersion;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/** Reads installed mod declarations without loading their classes, then runs Forge's sorter. */
public final class ModLoadOrderSmoke {
    public static void main(String[] args) throws Exception {
        ModAPIManager.INSTANCE.registerDataTableAndParseAPI(new ASMDataTable());
        Map<String, Declaration> declarations = new LinkedHashMap<>();
        Path mods = Paths.get(args[1]);
        try (Stream<Path> paths = Files.list(mods)) {
            for (Path path : (Iterable<Path>) paths.filter(p -> p.toString().endsWith(".jar"))::iterator) {
                readJar(path, declarations);
            }
        }
        try (InputStream input = Files.newInputStream(Paths.get(args[0], "com/arcanecore/ArcaneCore.class"))) {
            Declaration current = readMod(input);
            declarations.put(current.id, current);
        }
        if (!declarations.containsKey("conarm") || !declarations.containsKey("moretcon")) {
            throw new AssertionError("Armor regression requires the installed conarm and moretcon declarations");
        }
        verifySort(declarations, true, true);
        verifySort(declarations, true, false);
        verifySort(declarations, false, true);
        verifySort(declarations, false, false);
    }

    private static void verifySort(Map<String, Declaration> declarations, boolean armor, boolean more) throws Exception {
        Map<String, ModContainer> byId = new LinkedHashMap<>();
        for (Declaration declaration : declarations.values()) {
            if ((!armor && declaration.id.equals("conarm")) || (!more && declaration.id.equals("moretcon"))) continue;
            byId.put(declaration.id, declaration.container());
        }
        // Supply the isolated discovered-mod list without booting Minecraft's class loader.
        Class.forName("net.minecraftforge.fml.common.Loader").getMethod("setLoaded", Set.class)
                .invoke(null, byId.keySet());
        for (int seed = 0; seed < 5; seed++) {
            List<ModContainer> input = new ArrayList<>(byId.values());
            Collections.shuffle(input, new Random(seed));
            List<ModContainer> sorted = new ModSorter(input, byId).sort();
            if (armor && more) {
                int defaults = sorted.indexOf(byId.get("conarm"));
                int bridge = sorted.indexOf(byId.get("arcane_core"));
                int materials = sorted.indexOf(byId.get("moretcon"));
                if (!(defaults >= 0 && defaults < bridge && bridge < materials)) {
                    throw new AssertionError("Armor defaults must precede Moar TCon materials: " + sorted);
                }
            }
        }
        System.out.println("PASS: Forge sorts " + byId.size() + " installed mod declarations without cycles; conarm="
                + armor + ", moretcon=" + more);
    }

    private static void readJar(Path path, Map<String, Declaration> declarations) throws Exception {
        try (JarFile jar = new JarFile(path.toFile())) {
            Map<String, JsonObject> metadata = new LinkedHashMap<>();
            JarEntry info = jar.getJarEntry("mcmod.info");
            if (info != null) {
                try (InputStream input = jar.getInputStream(info)) {
                    JsonElement json = new JsonParser().parse(new InputStreamReader(input, StandardCharsets.UTF_8));
                    JsonElement entries = json.isJsonArray() ? json : json.getAsJsonObject().get("modList");
                    if (entries != null) for (JsonElement entry : entries.getAsJsonArray()) {
                        JsonObject item = entry.getAsJsonObject();
                        if (item.has("modid")) metadata.put(item.get("modid").getAsString(), item);
                    }
                } catch (JsonParseException error) {
                    // Forge also falls back to annotation defaults for malformed mcmod.info files.
                    metadata.clear();
                    System.out.println("INFO: using annotation defaults for malformed mcmod.info in " + path.getFileName());
                }
            }
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (!entry.getName().endsWith(".class") || entry.getName().startsWith("META-INF/")) continue;
                try (InputStream input = jar.getInputStream(entry)) {
                    Declaration declaration = readMod(input);
                    if (declaration == null) continue;
                    JsonObject item = metadata.get(declaration.id);
                    if (item != null && item.has("useDependencyInformation")
                            && item.get("useDependencyInformation").getAsBoolean()) {
                        declaration.rules = metadataRules(item);
                    }
                    declarations.put(declaration.id, declaration);
                }
            }
        }
    }

    private static String metadataRules(JsonObject metadata) {
        StringBuilder rules = new StringBuilder();
        for (String field : new String[] {"dependencies", "dependants"}) {
            if (!metadata.has(field)) continue;
            for (JsonElement entry : metadata.getAsJsonArray(field)) {
                rules.append(field.equals("dependencies") ? "after:" : "before:")
                        .append(entry.getAsString()).append(';');
            }
        }
        return rules.toString();
    }

    private static Declaration readMod(InputStream input) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (node.visibleAnnotations == null) return null;
        for (AnnotationNode annotation : node.visibleAnnotations) {
            if (!annotation.desc.equals("Lnet/minecraftforge/fml/common/Mod;")) continue;
            Declaration declaration = new Declaration();
            for (int i = 0; i < annotation.values.size(); i += 2) {
                if (annotation.values.get(i).equals("modid")) declaration.id = (String) annotation.values.get(i + 1);
                if (annotation.values.get(i).equals("dependencies")) declaration.rules = (String) annotation.values.get(i + 1);
            }
            return declaration;
        }
        return null;
    }

    private static final class Declaration {
        String id;
        String rules = "";

        ModContainer container() {
            List<ArtifactVersion> after = new ArrayList<>();
            List<ArtifactVersion> before = new ArrayList<>();
            Set<ArtifactVersion> required = new HashSet<>();
            for (String rule : rules.split(";")) {
                if (rule.trim().isEmpty()) continue;
                String[] parts = rule.trim().split(":", 2);
                String target = parts[1].split("@", 2)[0];
                ArtifactVersion version = new DefaultArtifactVersion(target, true);
                if (parts[0].contains("after")) after.add(version);
                if (parts[0].contains("before")) before.add(version);
                if (parts[0].startsWith("required-")) required.add(version);
            }
            return (ModContainer) Proxy.newProxyInstance(ModContainer.class.getClassLoader(),
                    new Class<?>[] {ModContainer.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "getModId": case "getName": case "toString": return id;
                            case "getDependencies": return after;
                            case "getDependants": return before;
                            case "getRequirements": return required;
                            case "getSortingRules": return rules;
                            case "isImmutable": return false;
                            case "hashCode": return System.identityHashCode(proxy);
                            case "equals": return proxy == args[0];
                            default: return null;
                        }
                    });
        }
    }
}
