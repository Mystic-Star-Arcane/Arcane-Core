package com.arcanecore.compat.startup;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Exercises cache lifetime and file-presence safety, then verifies production selectors. */
public final class FarmersDelightStartupSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        knifeSnapshots();
        recipePresence();
        verifyRelease(args[0], args.length > 1 ? args[1] : null);
        System.out.println("Farmer's Delight startup passed: scoped knife snapshots, immutable isolated results, "
                + "archive presence and invalidation, original parsing retained, release selectors.");
    }

    private static void knifeSnapshots() throws Exception {
        AtomicInteger scans = new AtomicInteger();
        Supplier<List<ItemStack>> enumerate = () -> {
            scans.incrementAndGet();
            ItemStack knife = new ItemStack(Items.STICK, 1, 7);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("knife_variant", "original");
            knife.setTagCompound(tag);
            return Collections.singletonList(knife);
        };
        JeiKnifeDisplayCache.get(enumerate);
        JeiKnifeDisplayCache.get(enumerate);
        check(scans.get() == 2, "calls outside registration keep the original behavior");
        JeiKnifeDisplayCache.register(() -> {
            List<ItemStack> first = JeiKnifeDisplayCache.get(enumerate);
            first.get(0).getTagCompound().setString("knife_variant", "consumer changed it");
            first.get(0).setCount(12);
            for (int i = 0; i < 100; i++) {
                List<ItemStack> next = JeiKnifeDisplayCache.get(enumerate);
                check(next.get(0).getCount() == 1 && next.get(0).getMetadata() == 7
                                && next.get(0).getTagCompound().getString("knife_variant").equals("original"),
                        "each recipe receives independent metadata, count and NBT");
                try {
                    next.clear();
                    throw new AssertionError("knife display list must remain immutable");
                } catch (UnsupportedOperationException expected) { }
            }
            check(scans.get() == 3, "100 recipe displays share one registry scan");
            JeiKnifeDisplayCache.register(() -> JeiKnifeDisplayCache.get(enumerate));
            check(scans.get() == 4, "nested registrations have independent snapshots");
            JeiKnifeDisplayCache.get(enumerate);
            check(scans.get() == 4, "outer registration is restored");
            Thread worker = new Thread(() -> {
                JeiKnifeDisplayCache.get(enumerate);
                JeiKnifeDisplayCache.get(enumerate);
            });
            worker.start();
            try { worker.join(); } catch (InterruptedException exception) { throw new AssertionError(exception); }
            check(scans.get() == 6, "other threads do not inherit startup state");
        });
        JeiKnifeDisplayCache.get(enumerate);
        check(scans.get() == 7, "registration releases its cache");
        try {
            JeiKnifeDisplayCache.register(() -> {
                JeiKnifeDisplayCache.get(enumerate);
                throw new IllegalStateException("registration failed");
            });
            throw new AssertionError("original failure must propagate");
        } catch (IllegalStateException expected) { }
        JeiKnifeDisplayCache.get(enumerate);
        check(scans.get() == 9, "exceptional registration also releases its cache");
        AtomicInteger emptyScans = new AtomicInteger();
        JeiKnifeDisplayCache.register(() -> {
            for (int i = 0; i < 5; i++) {
                check(JeiKnifeDisplayCache.get(() -> {
                    emptyScans.incrementAndGet();
                    return Collections.emptyList();
                }).isEmpty(), "an empty knife list is preserved");
            }
        });
        check(emptyScans.get() == 1, "empty results are also cached");
    }

    private static void recipePresence() throws Exception {
        Path directory = Files.createTempDirectory("arcane-fd-recipes-");
        Path archive = directory.resolve("recipes.jar");
        Path broken = directory.resolve("broken.jar");
        String root = "assets/farmersdelight/fd_recipes/";
        try {
            writeJar(archive, root + "cooking_pot/nested/soup.json",
                    root + "cutting_board/knife.json", "assets/other/fd_recipes/campfire/custom.json");
            check(FdRecipeResourceIndex.mayContain(archive.toFile(), root + "cooking_pot"),
                    "nested recipes work without explicit ZIP directory entries");
            check(FdRecipeResourceIndex.mayContain(archive.toFile(), root + "cutting_board/"),
                    "a trailing slash is supported");
            check(!FdRecipeResourceIndex.mayContain(archive.toFile(), root + "cutting"),
                    "sibling directories do not match by partial name");
            check(!FdRecipeResourceIndex.mayContain(archive.toFile(), root + "campfire"),
                    "another mod's namespace cannot make an absent directory appear present");
            check(FdRecipeResourceIndex.mayContain(archive.toFile(), "assets/other/fd_recipes/campfire"),
                    "third-party recipe namespaces are retained");
            long modified = Files.getLastModifiedTime(archive).toMillis();
            writeJar(archive, root + "campfire/added.json");
            Files.setLastModifiedTime(archive, FileTime.fromMillis(modified + 2000));
            check(FdRecipeResourceIndex.mayContain(archive.toFile(), root + "campfire")
                            && !FdRecipeResourceIndex.mayContain(archive.toFile(), root + "cooking_pot"),
                    "a changed archive invalidates both absent and present results");
            Files.write(broken, new byte[]{1, 2, 3});
            check(FdRecipeResourceIndex.mayContain(broken.toFile(), root + "campfire"),
                    "invalid archives fall through to the original scanner");
            check(FdRecipeResourceIndex.mayContain(directory.toFile(), root + "campfire")
                            && FdRecipeResourceIndex.mayContain(new File(directory.toFile(), "missing.jar"), root + "campfire")
                            && FdRecipeResourceIndex.mayContain(archive.toFile(), root + "../custom"),
                    "development, missing and unusual paths retain Forge behavior");
        } finally {
            Files.deleteIfExists(archive);
            Files.deleteIfExists(broken);
            Files.deleteIfExists(directory);
        }
    }

    private static void writeJar(Path file, String... names) throws Exception {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            for (String name : names) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write("{}".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
    }

    private static void verifyRelease(String releasePath, String installedPath) throws Exception {
        try (JarFile release = new JarFile(releasePath);
             JarFile installed = installedPath == null ? null : new JarFile(installedPath)) {
            try (InputStream stream = release.getInputStream(release.getJarEntry("mixins.arcane_core.farmersdelight_startup.json"))) {
                JsonObject config = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                check(config.getAsJsonArray("mixins").size() == 1 && config.getAsJsonArray("client").size() == 2,
                        "archive scanning is common-side; the JEI cache is client-only");
            }
            String prefix = "com/arcanecore/mixin/startup/";
            verifySelector(release, installed, prefix + "FarmersDelightJeiMixins$Registration.class",
                    "com/wdcftgg/farmersdelightlegacy/client/jei/FarmersDelightJeiPlugin.class",
                    "register(Lmezz/jei/api/IModRegistry;)V");
            verifySelector(release, installed, prefix + "FarmersDelightJeiMixins$KnifeDisplays.class",
                    "com/wdcftgg/farmersdelightlegacy/common/recipe/manager/KnifeItemManager.class",
                    "getJeiDisplayStacks()Ljava/util/List;");
            verifySelector(release, installed, prefix + "FarmersDelightRecipeScanMixin.class",
                    "com/wdcftgg/farmersdelightlegacy/common/util/RecipeResourceScanner.class",
                    "collectResources(Lnet/minecraftforge/fml/common/ModContainer;Ljava/lang/String;Ljava/util/List;)V");
        }
    }

    private static void verifySelector(JarFile release, JarFile installed, String mixin, String target, String selector) throws Exception {
        boolean found = false;
        for (MethodNode method : read(release, mixin).methods) {
            if (method.visibleAnnotations == null) continue;
            for (AnnotationNode annotation : method.visibleAnnotations) {
                if (!annotation.desc.endsWith("/WrapMethod;") && !annotation.desc.endsWith("/Inject;")) continue;
                for (int i = 0; i < annotation.values.size(); i += 2) {
                    if (annotation.values.get(i).equals("method")) {
                        found |= annotation.values.get(i + 1).equals(Collections.singletonList(selector));
                    }
                }
            }
        }
        check(found, "release selector matches " + selector);
        if (installed != null) {
            boolean exists = false;
            for (MethodNode method : read(installed, target).methods) exists |= selector.equals(method.name + method.desc);
            check(exists, "installed Farmer's Delight contains " + selector);
        }
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        check(jar.getJarEntry(name) != null, "missing class: " + name);
        try (InputStream input = jar.getInputStream(jar.getJarEntry(name))) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) != -1) data.write(buffer, 0, length);
            byte[] bytes = data.toByteArray();
            // Inspect modern Cleanroom bytecode with the build's ASM 5 without
            // loading those classes on Java 8 or changing the installed JAR.
            if (((bytes[6] & 255) << 8 | bytes[7] & 255) > 52) { bytes[6] = 0; bytes[7] = 52; }
            ClassNode result = new ClassNode();
            new ClassReader(bytes).accept(result, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return result;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
