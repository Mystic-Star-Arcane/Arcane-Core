import com.arcanecore.compat.IntegrationRequirements;
import com.arcanecore.compat.OptionalMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

import java.io.Reader;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Dependency/coverage checks plus actual class loading with optional mods denied. */
public final class OptionalIntegrationSmoke {
    public static void main(String[] args) throws Exception {
        Path compiled = Paths.get(args[0]);
        Path resources = Paths.get(args[1]);
        Path stubs = Paths.get(args[2]);
        verifyDeclarations(compiled, resources);
        verifyRuleCoverage(resources);
        verifyLateWorldgenLoading(compiled, stubs);
        verifyAutomaticSubscribers(compiled);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.noneOf(OptionalMod.class), false, false);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.noneOf(OptionalMod.class), true, false);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.noneOf(OptionalMod.class), true, true);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.of(OptionalMod.THAUMCRAFT), true, true);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.of(OptionalMod.ASTRAL_SORCERY), true, true);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.of(OptionalMod.BAUBLES_EX), true, false);
        verifyWithoutIntegrations(compiled, stubs, EnumSet.of(OptionalMod.RANDOM_THINGS), true, false);
        verifyWithoutIntegrations(compiled, stubs,
                EnumSet.of(OptionalMod.COFH_CORE, OptionalMod.THERMAL_FOUNDATION), true, false);
        verifyCompleteSelection(compiled, stubs, true);
        verifyCompleteSelection(compiled, stubs, false);
        System.out.println("PASS: minimal client/server and partial mod combinations load core entry points without optional classes");
    }

    private static void verifyDeclarations(Path compiled, Path resources) throws Exception {
        JsonObject metadata = readJson(resources.resolve("mcmod.info")).getAsJsonArray().get(0).getAsJsonObject();
        check(metadata.getAsJsonArray("requiredMods").size() == 1
                && metadata.getAsJsonArray("requiredMods").get(0).getAsString().equals("mixinbooter"),
                "metadata must require only MixinBooter");
        Set<String> declared = new HashSet<>();
        for (JsonElement dependency : metadata.getAsJsonArray("dependencies")) declared.add(dependency.getAsString());
        Set<String> declaredBefore = new HashSet<>();
        for (JsonElement dependant : metadata.getAsJsonArray("dependants")) declaredBefore.add(dependant.getAsString());
        ClassNode main = readClass(compiled.resolve("com/arcanecore/ArcaneCore.class"));
        String dependencies = null;
        for (AnnotationNode annotation : main.visibleAnnotations) {
            if (!annotation.desc.equals("Lnet/minecraftforge/fml/common/Mod;")) continue;
            for (int i = 0; i < annotation.values.size(); i += 2) {
                if (annotation.values.get(i).equals("dependencies")) dependencies = (String) annotation.values.get(i + 1);
            }
        }
        check(dependencies != null, "missing @Mod dependencies");
        Set<String> ordered = new HashSet<>();
        Set<String> orderedBefore = new HashSet<>();
        int required = 0;
        for (String dependency : dependencies.split(";")) {
            if (dependency.startsWith("required-")) {
                check(dependency.equals("required-after:mixinbooter"), "unexpected hard dependency: " + dependency);
                required++;
            } else if (dependency.startsWith("before:")) {
                orderedBefore.add(dependency.substring(dependency.indexOf(':') + 1));
                continue;
            } else {
                check(dependency.startsWith("after:"), "invalid optional dependency: " + dependency);
            }
            ordered.add(dependency.substring(dependency.indexOf(':') + 1));
        }
        check(required == 1 && ordered.equals(declared) && orderedBefore.equals(declaredBefore),
                "annotation/metadata dependency declarations differ");
        check(ordered.contains("conarm") && orderedBefore.contains("moretcon") && !ordered.contains("moretcon"),
                "armor defaults must initialize before Moar TCon material registration");
        declared.addAll(declaredBefore);
        for (OptionalMod mod : OptionalMod.values()) {
            check(declared.contains(mod.modId), "missing optional metadata: " + mod.modId);
        }
        System.out.println("PASS: MixinBooter is the only required mod; optional metadata and ordering agree");
    }

    private static void verifyRuleCoverage(Path resources) throws Exception {
        JsonObject configuration = readJson(resources.resolve("mixins.arcane_core.json")).getAsJsonObject();
        int count = 0;
        for (String group : new String[] {"mixins", "client", "server"}) {
            check(configuration.getAsJsonArray(group).size() == 0, "unguarded preparation list: " + group);
        }
        for (String group : new String[] {"integrationMixins", "integrationClient"}) {
            for (JsonElement element : configuration.getAsJsonArray(group)) {
                String name = element.getAsString();
                IntegrationRequirements.Rule rule = IntegrationRequirements.forMixin(name);
                check(rule != null, "ungated mixin: " + name);
                check(!rule.enabled(mod -> false), "mixin active with no optional mods: " + name);
                check(rule.enabled(mod -> true), "mixin cannot activate with complete dependencies: " + name);
                count++;
            }
        }
        JsonObject botania = readJson(resources.resolve("mixins.arcane_core.botania.json")).getAsJsonObject();
        Set<String> late = new HashSet<>();
        for (JsonElement element : botania.getAsJsonArray("mixins")) {
            String name = element.getAsString();
            check(late.add(name), "duplicate late mushroom mixin: " + name);
            check(IntegrationRequirements.forMixin(name).enabled(mod -> mod == OptionalMod.BOTANIA),
                    "late mushroom mixin requires more than Botania: " + name);
            for (String group : new String[] {"integrationMixins", "integrationClient"}) {
                for (JsonElement early : configuration.getAsJsonArray(group)) {
                    check(!early.getAsString().equals(name), "mushroom mixin still filtered during early loading: " + name);
                }
            }
            count++;
        }
        check(late.equals(new HashSet<>(Arrays.asList("BotaniaMushroomWorldgenMixin", "BotaniaMushroomHeightMixin"))),
                "late Botania configuration must contain both mushroom hooks");
        JsonObject thaumcraft = readJson(resources.resolve("mixins.arcane_core.thaumcraft.json")).getAsJsonObject();
        check(thaumcraft.getAsJsonArray("mixins").size() == 1
                && thaumcraft.getAsJsonArray("mixins").get(0).getAsString().equals("ThaumcraftNegativeCrystalsMixin"),
                "missing late crystal generation hook");
        check(IntegrationRequirements.forMixin("ThaumcraftNegativeCrystalsMixin")
                .enabled(mod -> mod == OptionalMod.THAUMCRAFT), "crystals must only require Thaumcraft");
        for (JsonElement early : configuration.getAsJsonArray("integrationMixins")) {
            check(!early.getAsString().equals("ThaumcraftNegativeCrystalsMixin"), "crystal hook must load late");
        }
        count++;
        check(count == IntegrationRequirements.mixins().size(), "rules/configuration coverage differs");
        check(!IntegrationRequirements.ASTRAL_RESEARCH.enabled(mod -> mod == OptionalMod.THAUMCRAFT), "Astral missing");
        check(!IntegrationRequirements.ASTRAL_RESEARCH.enabled(mod -> mod == OptionalMod.ASTRAL_SORCERY), "Thaumcraft missing");
        check(IntegrationRequirements.ASTRAL_RESEARCH.enabled(EnumSet.of(OptionalMod.THAUMCRAFT, OptionalMod.ASTRAL_SORCERY)::contains), "Astral pair");
        check(!IntegrationRequirements.TIME_BOTTLE.enabled(mod -> mod == OptionalMod.BAUBLES_EX), "Random Things missing");
        check(!IntegrationRequirements.TIME_BOTTLE.enabled(mod -> mod == OptionalMod.RANDOM_THINGS), "BaublesEX missing");
        check(!IntegrationRequirements.THERMAL.enabled(mod -> mod != OptionalMod.THERMAL_EXPANSION), "Thermal Expansion missing");
        check(!IntegrationRequirements.CONCILIUM_JEI.enabled(mod -> mod != OptionalMod.THAUMIC_JEI), "ThaumicJEI missing");
        check(!IntegrationRequirements.forMixin("MekanismThreadUpgradeMixin")
                .enabled(mod -> mod == OptionalMod.MEKANISM), "thread upgrade module missing");
        check(IntegrationRequirements.TRANSPARENT_MACHINES.enabled(mod -> mod == OptionalMod.NUCLEARCRAFT), "independent transparent machine");
        check(IntegrationRequirements.forMixin("BotaniaMushroomWorldgenMixin")
                .enabled(mod -> mod == OptionalMod.BOTANIA), "mushrooms must not require AE2 or a height mod");
        check(!IntegrationRequirements.forMixin("BotaniaMushroomHeightMixin")
                .enabled(mod -> mod == OptionalMod.FFD), "mushroom compatibility requires Botania");
        System.out.println("PASS: all " + count + " configured mixins have dependency rules; cross-mod pairs require both sides");
    }

    private static void verifyLateWorldgenLoading(Path compiled, Path stubs) throws Exception {
        try (IsolatedLoader loader = new IsolatedLoader(new URL[] {stubs.toUri().toURL(), compiled.toUri().toURL()},
                EnumSet.noneOf(OptionalMod.class), false)) {
            Class<?> forgeLoader = loader.loadClass("net.minecraftforge.fml.common.Loader");
            Class<?> core = loader.loadClass("com.arcanecore.ArcaneCore");
            check(Arrays.asList(core.getInterfaces()).stream()
                    .anyMatch(type -> type.getName().equals("zone.rong.mixinbooter.ILateMixinLoader")),
                    "Forge mod entry point is not discoverable as a late mixin loader");
            Object instance = core.newInstance();
            String config = "mixins.arcane_core.botania.json";
            String crystals = "mixins.arcane_core.thaumcraft.json";
            check(core.getMethod("getMixinConfigs").invoke(instance).equals(Arrays.asList(config, crystals)),
                    "late mixin configuration missing from loader");
            Method gate = core.getMethod("shouldMixinConfigQueue", String.class);
            check(!(Boolean) gate.invoke(instance, config), "Botania mixins queued without Botania");
            check(!(Boolean) gate.invoke(instance, crystals), "crystal mixin queued without Thaumcraft");
            // Reproduce the real loading order: the early resource check missed Botania,
            // then Forge discovered it. That earlier negative must not disable the late pass.
            check(loader.getResource(OptionalMod.BOTANIA.marker) == null, "Botania must be absent on early class path");
            forgeLoader.getMethod("setLoaded", Set.class).invoke(null, Collections.singleton("botania"));
            check((Boolean) gate.invoke(instance, config), "early resource miss still disables discovered Botania");
            check(!(Boolean) gate.invoke(instance, crystals), "Botania alone enabled Thaumcraft crystals");
            check(loader.getResource(OptionalMod.THAUMCRAFT.marker) == null, "Thaumcraft must be absent on early class path");
            forgeLoader.getMethod("setLoaded", Set.class).invoke(null, Collections.singleton("thaumcraft"));
            check((Boolean) gate.invoke(instance, crystals), "early resource miss still disables discovered Thaumcraft");
            check(!(Boolean) gate.invoke(instance, config), "Thaumcraft alone enabled Botania mushrooms");
            forgeLoader.getMethod("setLoaded", Set.class).invoke(null, new HashSet<>(Arrays.asList("botania", "thaumcraft")));
            check((Boolean) gate.invoke(instance, config) && (Boolean) gate.invoke(instance, crystals),
                    "both worldgen integrations must coexist");
            check(!(Boolean) gate.invoke(instance, "unknown.json"), "unknown late config accepted");
            check(loader.loaded.stream().noneMatch(name -> name.startsWith("vazkii.botania.") || name.startsWith("thaumcraft.")),
                    "late discovery initialized optional mod classes");
        }
        System.out.println("PASS: mushroom/crystal mixins queue independently after mod discovery; absent integrations stay disabled");
    }

    private static void verifyAutomaticSubscribers(Path compiled) throws Exception {
        Set<String> actual = new HashSet<>();
        try (Stream<Path> paths = Files.walk(compiled.resolve("com/arcanecore"))) {
            for (Path path : (Iterable<Path>) paths.filter(file -> file.toString().endsWith(".class"))::iterator) {
                ClassNode node = readClass(path);
                if (node.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : node.visibleAnnotations) {
                    if (annotation.desc.equals("Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;")) actual.add(node.name);
                }
            }
        }
        Set<String> expected = new HashSet<>(Arrays.asList("com/arcanecore/ArcaneCore$RegistryHandler",
                "com/arcanecore/event/ArcaneCoreEvents", "com/arcanecore/client/ArcaneCoreClient"));
        check(actual.equals(expected), "optional subscriber still registers unconditionally: " + actual);
        System.out.println("PASS: optional event subscribers are registered through guarded entry points");
    }

    private static void verifyWithoutIntegrations(Path compiled, Path stubs, Set<OptionalMod> installed,
            boolean client, boolean jei) throws Exception {
        URL[] urls = {stubs.toUri().toURL(), compiled.toUri().toURL()};
        try (IsolatedLoader loader = new IsolatedLoader(urls, installed, jei)) {
            configureSide(loader, client);
            Class<?> launch = loader.loadClass("net.minecraft.launchwrapper.Launch");
            Object launchLoader = loader.loadClass("net.minecraft.launchwrapper.LaunchClassLoader")
                    .getConstructor(ClassLoader.class).newInstance(loader);
            launch.getField("classLoader").set(null, launchLoader);
            Object plugin = loader.loadClass("com.arcanecore.mixin.ArcaneCoreMixinPlugin").newInstance();
            Method gate = plugin.getClass().getMethod("shouldApplyMixin", String.class, String.class);
            for (String mixin : IntegrationRequirements.mixins().keySet()) {
                boolean enabled = (Boolean) gate.invoke(plugin, "unused.Target", "com.arcanecore.mixin." + mixin);
                // HeightBackend adds its own provider selection after the shared rule.
                if (!mixin.startsWith("CaveBiomes") && !mixin.startsWith("CavesNotCliffs")) {
                    check(enabled == IntegrationRequirements.forMixin(mixin).enabled(installed::contains), "early gate: " + mixin);
                }
            }
            check(!loader.loaded.contains("net.minecraftforge.fml.common.Loader"), "early gate initialized Forge's mod list");
            List<?> selection = (List<?>) plugin.getClass().getMethod("getMixins").invoke(plugin);
            for (Object name : selection) {
                check(IntegrationRequirements.forMixin((String) name).enabled(installed::contains),
                        "selected incomplete integration: " + name);
            }
            Class<?> forgeLoader = loader.loadClass("net.minecraftforge.fml.common.Loader");
            Set<String> ids = new HashSet<>();
            for (OptionalMod mod : installed) ids.add(mod.modId);
            forgeLoader.getMethod("setLoaded", Set.class).invoke(null, ids);
            Class<?> handler = loader.loadClass("net.minecraftforge.fml.common.FMLCommonHandler");
            @SuppressWarnings({"rawtypes", "unchecked"})
            Object side = Enum.valueOf((Class) handler.getField("side").getType(), client ? "CLIENT" : "SERVER");
            handler.getField("side").set(null, side);
            Class<?> core = loader.loadClass("com.arcanecore.ArcaneCore");
            Object instance = core.newInstance();
            core.getDeclaredFields();
            for (Method method : core.getDeclaredMethods()) {
                if (method.getName().equals("init") || method.getName().equals("postInit") || method.getName().equals("loadComplete")) {
                    method.invoke(instance, new Object[] {null});
                }
            }
            Class<?> registry = loader.loadClass("com.arcanecore.ArcaneCore$RegistryHandler");
            for (Method method : registry.getDeclaredMethods()) {
                if (method.getName().equals("registerBlocks")) method.invoke(null, new Object[] {null});
            }
            loader.loadClass("com.arcanecore.event.ArcaneCoreEvents").getDeclaredMethods();
            if (client) {
                for (Method method : loader.loadClass("com.arcanecore.client.ArcaneCoreClient").getDeclaredMethods()) {
                    if (method.getName().equals("registerModels") || method.getName().equals("repairBakedModels")) {
                        method.invoke(null, new Object[] {null});
                    }
                }
            }
            if (jei) {
                Class<?> entry = loader.loadClass("com.arcanecore.compat.thaumicconcilium.ThaumicConciliumJeiPlugin");
                Object entryInstance = entry.newInstance();
                for (Method method : entry.getDeclaredMethods()) method.invoke(entryInstance, new Object[] {null});
                check(!loader.loaded.contains("com.arcanecore.compat.thaumicconcilium.ThaumicConciliumJeiPlugin$Delegate"), "missing Thaumcraft delegate was loaded");
            }
        }
    }

    private static void verifyCompleteSelection(Path compiled, Path stubs, boolean client) throws Exception {
        try (IsolatedLoader loader = new IsolatedLoader(new URL[] {stubs.toUri().toURL(), compiled.toUri().toURL()},
                EnumSet.allOf(OptionalMod.class), true)) {
            configureSide(loader, client);
            Object launchLoader = loader.loadClass("net.minecraft.launchwrapper.LaunchClassLoader")
                    .getConstructor(ClassLoader.class).newInstance(loader);
            loader.loadClass("net.minecraft.launchwrapper.Launch").getField("classLoader").set(null, launchLoader);
            Object plugin = loader.loadClass("com.arcanecore.mixin.ArcaneCoreMixinPlugin").newInstance();
            List<?> selected = (List<?>) plugin.getClass().getMethod("getMixins").invoke(plugin);
            // With both height providers, retain CaveBiomes priority and skip
            // the boat patch already provided by FFD.
            check(selected.contains("CaveBiomesSurfaceBiomeWorldMixin"), "CaveBiomes height priority");
            check(!selected.contains("CaveBiomesFluidloggedBoatMixin"), "FFD boat duplication");
            check(selected.contains("HammerLibLocalSplashMixin") == client, "client mixin side filter");
            check(selected.contains("BlockResearchTableMixin"), "common integration missing");
            check(!loader.loaded.contains("net.minecraftforge.fml.common.Loader"), "selector loaded Forge mod list");
        }
        System.out.println("PASS: complete " + (client ? "client" : "server") + " selection respects side and height-provider priority");
    }

    private static void configureSide(ClassLoader loader, boolean client) throws Exception {
        Class<?> environment = loader.loadClass("org.spongepowered.asm.mixin.MixinEnvironment");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object side = Enum.valueOf((Class) environment.getField("side").getType(), client ? "CLIENT" : "SERVER");
        environment.getField("side").set(null, side);
    }

    private static JsonElement readJson(Path path) throws Exception {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader);
        }
    }

    private static ClassNode readClass(Path path) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(Files.readAllBytes(path)).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return node;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class IsolatedLoader extends URLClassLoader {
        private final Set<OptionalMod> installed;
        private final boolean jei;
        private final List<String> loaded = new ArrayList<>();

        IsolatedLoader(URL[] urls, Set<OptionalMod> installed, boolean jei) {
            super(urls, OptionalIntegrationSmoke.class.getClassLoader());
            this.installed = installed;
            this.jei = jei;
        }

        @Override
        public URL getResource(String name) {
            for (OptionalMod mod : OptionalMod.values()) {
                if (name.equals(mod.marker)) {
                    return installed.contains(mod) ? super.getResource("net/minecraftforge/fml/common/Loader.class") : null;
                }
            }
            return super.getResource(name);
        }

        @Override
        protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            for (String prefix : new String[] {"thaumcraft.", "cofh.", "baubles.", "lumien.randomthings.",
                    "vazkii.botania.", "com.aeternal.botaniverse.", "hellfirepvp.astralsorcery.", "appeng.",
                    "co.neeve.nae2.", "com.glodblock.github.", "org.dimdev.jeid.", "net.celestiald.", "xy177.",
                    "mods.favoslav.", "mekanism.", "nc.", "morph.avaritia.", "blusunrize.", "com.existingeevee.",
                    "slimeknights.", "crafttweaker.", "com.blamejared.", "nyonio.", "mcjty.xnet.", "com.zeitheron.",
                    "de.keksuccino.", "team.chisel.ctm.", "github.kasuminova.", "alexiil.", "git.jbredwards.", "suike."}) {
                if (name.startsWith(prefix)) throw new AssertionError("Attempted to load absent mod class: " + name);
            }
            if (!jei && name.startsWith("mezz.jei.")) throw new AssertionError("Attempted to load absent JEI: " + name);
            boolean local = name.startsWith("com.arcanecore.")
                    || name.startsWith("org.spongepowered.asm.mixin.MixinEnvironment")
                    || name.equals("net.minecraftforge.fml.common.Loader")
                    || name.equals("net.minecraftforge.fml.common.FMLCommonHandler") || name.startsWith("net.minecraft.launchwrapper.");
            if (local) {
                Class<?> type = findLoadedClass(name);
                if (type == null) {
                    type = findClass(name);
                    loaded.add(name);
                }
                if (resolve) resolveClass(type);
                return type;
            }
            return super.loadClass(name, resolve);
        }
    }
}
