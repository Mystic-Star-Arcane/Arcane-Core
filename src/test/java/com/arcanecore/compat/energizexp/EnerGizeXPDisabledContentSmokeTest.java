package com.arcanecore.compat.energizexp;

import com.arcanecore.mixin.EnerGizeXPRegistryMixin;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Checks registry filtering and recipe removal against the installed mod without launching Minecraft. */
public final class EnerGizeXPDisabledContentSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        List<Object> registered = new ArrayList<>();
        IForgeRegistry<?> registry = (IForgeRegistry<?>) Proxy.newProxyInstance(
                IForgeRegistry.class.getClassLoader(), new Class<?>[]{IForgeRegistry.class},
                (proxy, method, arguments) -> {
                    if ("register".equals(method.getName())) registered.add(arguments[0]);
                    return null;
                });
        Method filter = EnerGizeXPRegistryMixin.class.getDeclaredMethod(
                "arcaneCore$skipDisabledEnerGizeXPEntry", IForgeRegistry.class, IForgeRegistryEntry.class);
        filter.setAccessible(true);
        for (String name : Arrays.asList("lead_ingot", "iron_gear", "lead_ore", "lead_block", "machine_casing")) {
            Item item = new Item().setRegistryName(new ResourceLocation("energizexp", name));
            filter.invoke(null, registry, item);
        }
        check(registered.isEmpty(), "all five disabled entries are excluded");
        for (String name : Arrays.asList("xpconv_basic", "xpconv_advanced", "xpconv_elite")) {
            filter.invoke(null, registry, new Item().setRegistryName(new ResourceLocation("energizexp", name)));
        }
        filter.invoke(null, registry, new Item().setRegistryName(new ResourceLocation("other", "lead_ingot")));
        check(registered.size() == 4, "converters and other namespaces remain registered");

        check(disabled("{\"key\":{\"C\":{\"item\":\"machine_casing\"}}}", "energizexp"),
                "local ingredient uses recipe namespace");
        check(disabled("{\"result\":\"energizexp:iron_gear\"}", "other"), "string result");
        check(disabled("{\"ingredients\":[[{\"item\":\"energizexp:lead_ingot\"}]]}", "other"),
                "nested ingredients from any recipe namespace");
        check(!disabled("{\"ingredients\":[{\"item\":\"other:lead_ingot\"},{\"ore\":\"ingotLead\"}]}", "energizexp"),
                "other lead items and ore dictionary ingredients remain valid");
        check(!disabled("{\"result\":{\"item\":\"energizexp:xpconv_advanced\"}}", "energizexp"),
                "unaffected machine recipe remains valid");
        JsonObject early = resource("/mixins.arcane_core.json");
        JsonObject late = resource("/mixins.arcane_core.energizexp.json");
        for (String group : Arrays.asList("mixins", "client")) {
            for (JsonElement entry : late.getAsJsonArray(group)) {
                check(!early.getAsJsonArray("integrationMixins").contains(entry)
                        && !early.getAsJsonArray("integrationClient").contains(entry),
                        "disabled-content hooks must only load after mod discovery: " + entry);
            }
        }

        if (args.length > 0) checkInstalledJar(args[0]);
        System.out.println("EnerGizeXP disabled-content smoke test passed.");
    }

    private static void checkInstalledJar(String path) throws Exception {
        try (JarFile jar = new JarFile(path)) {
            ClassNode registry = readClass(jar, "registry/RegistryHandler");
            int registrations = 0;
            for (MethodNode method : registry.methods) {
                if ("onBlockRegister".equals(method.name) || "onItemRegister".equals(method.name)) {
                    registrations += calls(method, "net/minecraftforge/registries/IForgeRegistry", "register");
                }
            }
            check(registrations == 3, "redirect matches all three actual registration call sites");
            ClassNode lifecycle = readClass(jar, "EnerGizeXP");
            for (MethodNode method : lifecycle.methods) {
                if (!"init".equals(method.name)) continue;
                check(calls(method, "mods/favoslav/energizexp/registry/RegistryHandler", "registerRecipes") == 1,
                        "lead smelting call exists");
                for (String recipe : Arrays.asList("registerLeadDustSmelting", "registerMekanismEnrichmentRecipe")) {
                    check(calls(method, "mods/favoslav/energizexp/compatibility/MekanismCompatibility", recipe) == 1,
                            "Mekanism integration call exists: " + recipe);
                }
            }
            check(hasMethod(readClass(jar, "world/WorldGenLeadOre"), "generate"), "world generator target");
            check(hasMethod(readClass(jar, "proxy/ClientProxy"), "registerItemRenderer"), "client model target");
            check(hasMethod(readClass(jar, "gui/tabs/CreativeTab"), "func_78018_a"), "production creative-tab method");
            int removed = 0;
            int preserved = 0;
            for (JarEntry entry : java.util.Collections.list(jar.entries())) {
                if (!entry.getName().startsWith("assets/energizexp/recipes/") || !entry.getName().endsWith(".json")) continue;
                try (InputStreamReader reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                    boolean skip = EnerGizeXPDisabledContent.containsDisabledItem(new JsonParser().parse(reader), "energizexp");
                    boolean expected = !entry.getName().endsWith("xpconv_advanced.json") && !entry.getName().endsWith("xpconv_elite.json");
                    check(skip == expected, "actual recipe filtering: " + entry.getName());
                    if (skip) removed++; else preserved++;
                }
            }
            check(removed == 5 && preserved == 2, "five invalid recipes removed, two valid recipes preserved");
            System.out.println("Installed EnerGizeXP JAR: 3 registry targets, 5 removed recipes, 2 preserved recipes verified.");
        }
    }

    private static boolean hasMethod(ClassNode node, String name) {
        for (MethodNode method : node.methods) if (name.equals(method.name)) return true;
        return false;
    }

    private static int calls(MethodNode method, String owner, String name) {
        int count = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (owner.equals(call.owner) && name.equals(call.name)) count++;
            }
        }
        return count;
    }

    private static ClassNode readClass(JarFile jar, String suffix) throws Exception {
        try (InputStream stream = jar.getInputStream(jar.getJarEntry("mods/favoslav/energizexp/" + suffix + ".class"))) {
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }

    private static JsonObject resource(String path) throws Exception {
        try (InputStreamReader reader = new InputStreamReader(
                EnerGizeXPDisabledContentSmokeTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader).getAsJsonObject();
        }
    }

    private static boolean disabled(String json, String domain) {
        return EnerGizeXPDisabledContent.containsDisabledItem(new JsonParser().parse(json), domain);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
