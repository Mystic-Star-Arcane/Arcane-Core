package com.arcanecore.compat.cogwork;

import com.arcanecore.mixin.cogwork.CogworkCrushedRawOreDictionaryMixin;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarFile;

/** Verify the two ore families and the exact registration ordinal in the installed Cogwork JAR. */
public final class CogworkCrushedRawOreDictionarySmokeTest {
    private static final String MIXIN = "com/arcanecore/mixin/cogwork/CogworkCrushedRawOreDictionaryMixin.class";

    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        Method suppress = CogworkCrushedRawOreDictionaryMixin.class.getDeclaredMethod(
                "arcaneCore$skipOrdinaryCrushedAlias", String.class, Item.class);
        suppress.setAccessible(true);
        for (String suffix : Arrays.asList("Irradium", "AstralStarmetal", "Mithril", "Mythril", "Aluminum", "Aluminium")) {
            String ordinary = "crushedArcaneCoreTest" + suffix;
            String raw = "crushedRawArcaneCoreTest" + suffix;
            Item crushedRaw = Items.PRISMARINE_CRYSTALS;
            Item crushed = Items.FLINT;
            OreDictionary.registerOre(ordinary, crushed);
            // Replay Cogwork's alias loop: only the first call is redirected by the mixin.
            suppress.invoke(null, ordinary, crushedRaw);
            OreDictionary.registerOre(raw, crushedRaw);
            check(hasOre(crushedRaw, raw) && !hasOre(crushedRaw, ordinary),
                    "crushed raw ores only have their crushedRaw alias: " + suffix);
            check(hasOre(crushed, ordinary) && !hasOre(crushed, raw),
                    "ordinary crushed ores keep their existing crushed alias: " + suffix);
            check(!hasOre(Items.IRON_INGOT, ordinary) && !hasOre(Items.IRON_INGOT, raw),
                    "unrelated items are not assigned to either category");
        }
        try (JarFile release = new JarFile(args[0])) {
            ClassNode mixin = read(release, MIXIN);
            AnnotationNode redirect = null;
            for (MethodNode method : mixin.methods) {
                if (method.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    if (annotation.desc.endsWith("/Redirect;")) redirect = annotation;
                }
            }
            check(redirect != null, "the release contains the registration redirect");
            AnnotationNode at = (AnnotationNode) value(redirect, "at");
            check(value(at, "ordinal").equals(0) && value(redirect, "require").equals(1)
                    && value(redirect, "allow").equals(1), "only the first alias registration is suppressed");
            String selector = (String) ((List<?>) value(redirect, "method")).get(0);
            String target = (String) value(at, "target");
            if (args.length > 1) verifyInstalledJar(args[1], selector, target);
            try (InputStream stream = release.getInputStream(
                    release.getJarEntry("mixins.arcane_core.cogwork_ore_dictionary.json"))) {
                JsonObject config = new JsonParser().parse(new InputStreamReader(stream, "UTF-8")).getAsJsonObject();
                check(config.getAsJsonArray("mixins").size() == 1
                                && config.getAsJsonArray("mixins").get(0).getAsString().equals("CogworkCrushedRawOreDictionaryMixin"),
                        "the fix is a separate common-side integration, not dependent on UniDict");
            }
            ClassNode lifecycle = read(release, "com/arcanecore/ArcaneCore.class");
            boolean listed = false;
            boolean gated = false;
            for (MethodNode method : lifecycle.methods) {
                boolean mentionsConfig = false;
                boolean checksCogwork = false;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof org.objectweb.asm.tree.LdcInsnNode)) continue;
                    Object constant = ((org.objectweb.asm.tree.LdcInsnNode) instruction).cst;
                    mentionsConfig |= "mixins.arcane_core.cogwork_ore_dictionary.json".equals(constant);
                    checksCogwork |= "cogworkbridge".equals(constant);
                }
                listed |= method.name.equals("getMixinConfigs") && mentionsConfig;
                gated |= method.name.equals("shouldMixinConfigQueue") && mentionsConfig && checksCogwork;
            }
            check(listed && gated, "the late loader lists the fix and gates it on Cogwork Bridge");
        }
        System.out.println("Cogwork crushed ore dictionary passed: crushedRaw-only raw ores, unchanged ordinary crushed ores, "
                + "material aliases and exact production registration selector.");
    }

    private static void verifyInstalledJar(String path, String selector, String target) throws Exception {
        try (JarFile installed = new JarFile(path)) {
            ClassNode original = read(installed, "com/cogwork/cogworkbridge/content/processing/CompatCrushedOres.class");
            MethodNode registration = null;
            for (MethodNode method : original.methods) {
                if (selector.equals(method.name + method.desc)) registration = method;
            }
            check(registration != null, "the installed Cogwork registration method matches the release selector");
            List<String> prefixes = new ArrayList<>();
            String prefix = null;
            for (AbstractInsnNode instruction : registration.instructions.toArray()) {
                if (instruction instanceof InvokeDynamicInsnNode) {
                    for (Object argument : ((InvokeDynamicInsnNode) instruction).bsmArgs) {
                        if (argument instanceof String && ((String) argument).startsWith("crushed")) prefix = (String) argument;
                    }
                }
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (target.equals("L" + call.owner + ";" + call.name + call.desc)) prefixes.add(prefix);
            }
            check(prefixes.equals(Arrays.asList("crushed\u0001", "crushedRaw\u0001")),
                    "production ordinal 0 is crushed + alias; ordinal 1 remains crushedRaw + alias");
            System.out.println("Installed Cogwork JAR verified: erroneous crushed registration removed at source; crushedRaw registration retained.");
        }
    }

    private static boolean hasOre(Item item, String name) {
        for (int id : OreDictionary.getOreIDs(new ItemStack(item))) {
            if (name.equals(OreDictionary.getOreName(id))) return true;
        }
        return false;
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (InputStream stream = jar.getInputStream(jar.getJarEntry(name))) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = stream.read(chunk)) != -1) buffer.write(chunk, 0, count);
            byte[] bytes = buffer.toByteArray();
            // FG3's test classpath uses ASM 5, while Cogwork targets modern Cleanroom Java.
            // Only normalize the version in this in-memory inspection copy; never load or write it.
            // The registration method uses ordinary instructions and invokedynamic supported by ASM 5.
            int major = ((bytes[6] & 255) << 8) | (bytes[7] & 255);
            if (major > 52) {
                bytes[6] = 0;
                bytes[7] = 52;
            }
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation value: " + key);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
