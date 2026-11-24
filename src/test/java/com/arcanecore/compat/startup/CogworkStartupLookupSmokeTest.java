package com.arcanecore.compat.startup;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.jar.JarFile;

/** Preserves real registry matches while isolating preview lookup caches from gameplay. */
public final class CogworkStartupLookupSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        final InventoryCrafting grid = grid(3, 3);
        for (int slot = 0; slot < 9; slot++) grid.setInventorySlotContents(slot, new ItemStack(Items.IRON_INGOT));
        IRecipe expected = CraftingManager.findMatchingRecipe(grid, null);
        check(expected != null, "the real vanilla registry has an iron-block recipe");
        AtomicInteger scans = new AtomicInteger();
        Supplier<IRecipe> original = () -> {
            scans.incrementAndGet();
            return CraftingManager.findMatchingRecipe(grid, null);
        };
        StartupCraftingLookup.find(grid, null, original);
        StartupCraftingLookup.find(grid, null, original);
        check(scans.get() == 2, "calls outside the preview scope are never cached");
        StartupCraftingLookup.during(() -> {
            for (int i = 0; i < 100; i++) {
                check(StartupCraftingLookup.find(grid, null, original) == expected,
                        "the exact first matching recipe from the real registry is retained");
            }
            check(scans.get() == 3, "100 identical grids use only one full registry scan");
            InventoryCrafting copy = grid(3, 3);
            for (int i = 0; i < 9; i++) copy.setInventorySlotContents(i, grid.getStackInSlot(i).copy());
            check(StartupCraftingLookup.find(copy, null, () -> { throw new AssertionError("duplicate rescan"); }) == expected,
                    "fresh inventories with identical contents share the result");
            assertNewKey(grid, scans, expected);
            StartupCraftingLookup.during(() -> StartupCraftingLookup.find(grid, null, original));
            int afterNested = scans.get();
            StartupCraftingLookup.find(grid, null, original);
            check(scans.get() == afterNested, "nested registration restores the outer cache");
            return null;
        });
        int completed = scans.get();
        StartupCraftingLookup.find(grid, null, original);
        check(scans.get() == completed + 1, "the cache is released after preview construction");
        try {
            StartupCraftingLookup.during(() -> {
                StartupCraftingLookup.find(grid, null, original);
                throw new IllegalStateException("preview failed");
            });
            throw new AssertionError("original failures must propagate");
        } catch (IllegalStateException expectedFailure) { }
        completed = scans.get();
        StartupCraftingLookup.find(grid, null, original);
        check(scans.get() == completed + 1, "exceptional construction also releases the cache");
        StartupCraftingLookup.during(() -> {
            InventoryCrafting noRecipe = grid(3, 3);
            noRecipe.setInventorySlotContents(4, new ItemStack(Items.BLAZE_POWDER, 17));
            int before = scans.get();
            for (int i = 0; i < 8; i++) {
                check(StartupCraftingLookup.find(noRecipe, null, () -> {
                    scans.incrementAndGet(); return null;
                }) == null, "a recipe miss is preserved");
            }
            check(scans.get() == before + 1, "missing recipes are also cached");
            return null;
        });
        StartupCraftingLookup.during(() -> {
            InventoryCrafting tagged = grid(2, 2);
            ItemStack input = new ItemStack(Items.DYE, 1, 4);
            NBTTagCompound data = new NBTTagCompound(); data.setString("variant", "a");
            input.setTagCompound(data); tagged.setInventorySlotContents(0, input);
            AtomicInteger variants = new AtomicInteger();
            Supplier<IRecipe> resolve = () -> { variants.incrementAndGet(); return expected; };
            StartupCraftingLookup.find(tagged, null, resolve);
            data.setString("variant", "b");
            StartupCraftingLookup.find(tagged, null, resolve);
            data.setString("variant", "a");
            StartupCraftingLookup.find(tagged, null, resolve);
            check(variants.get() == 2, "mutating then restoring NBT does not corrupt stored keys");
            input.setCount(257);
            StartupCraftingLookup.find(tagged, null, resolve);
            input.setCount(1);
            input.setItemDamage(65540);
            StartupCraftingLookup.find(tagged, null, resolve);
            check(variants.get() == 4, "large counts and damage values do not collide with byte/short persistence values");
            return null;
        });
        verifyTargets(args[0], args.length > 1 ? args[1] : null);
        System.out.println("Cogwork startup lookup passed: 100 identical lookups -> one real registry scan, "
                + "first match preserved, independent item/meta/count/NBT/layout keys, misses and cache cleanup, production selector.");
    }

    private static void assertNewKey(InventoryCrafting grid, AtomicInteger scans, IRecipe value) {
        Supplier<IRecipe> scan = () -> { scans.incrementAndGet(); return value; };
        int before = scans.get();
        grid.getStackInSlot(0).setCount(2);
        StartupCraftingLookup.find(grid, null, scan);
        grid.getStackInSlot(0).setItemDamage(1);
        StartupCraftingLookup.find(grid, null, scan);
        NBTTagCompound tag = new NBTTagCompound(); tag.setString("variant", "a");
        grid.getStackInSlot(0).setTagCompound(tag);
        StartupCraftingLookup.find(grid, null, scan);
        tag.setString("variant", "b");
        StartupCraftingLookup.find(grid, null, scan);
        grid.setInventorySlotContents(0, new ItemStack(Items.GOLD_INGOT));
        StartupCraftingLookup.find(grid, null, scan);
        InventoryCrafting resized = grid(1, 9);
        for (int i = 0; i < 9; i++) resized.setInventorySlotContents(i, grid.getStackInSlot(i).copy());
        StartupCraftingLookup.find(resized, null, scan);
        ItemStack move = grid.getStackInSlot(0);
        grid.setInventorySlotContents(0, grid.getStackInSlot(1)); grid.setInventorySlotContents(1, move);
        StartupCraftingLookup.find(grid, null, scan);
        check(scans.get() == before + 7, "count, metadata, NBT mutation, item, dimensions and slot order are distinct");
    }

    private static InventoryCrafting grid(int width, int height) {
        return new InventoryCrafting(new Container() {
            @Override public boolean canInteractWith(EntityPlayer player) { return false; }
        }, width, height);
    }

    private static void verifyTargets(String releasePath, String installedPath) throws Exception {
        try (JarFile release = new JarFile(releasePath);
             JarFile installed = installedPath == null ? null : new JarFile(installedPath)) {
            ClassNode mixin = read(release, "com/arcanecore/mixin/startup/CogworkCompactingJeiMixin.class");
            check(release.getJarEntry("mixins.arcane_core.cogwork_startup.json") != null, "optional client integration is shipped");
            if (installed == null) return;
            ClassNode target = read(installed, "com/cogwork/cogworkbridge/compat/jei/ProcessingJEI.class");
            int redirects = 0;
            for (MethodNode handler : mixin.methods) {
                if (handler.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : handler.visibleAnnotations) {
                    if (!annotation.desc.endsWith("/Redirect;") && !annotation.desc.endsWith("/WrapMethod;")) continue;
                    String selector = (String) ((List<?>) value(annotation, "method")).get(0);
                    MethodNode matched = null;
                    for (MethodNode method : target.methods) {
                        if (selector.equals(method.name + method.desc)) matched = method;
                    }
                    check(matched != null, "the installed Cogwork preview method matches " + selector);
                    if (!annotation.desc.endsWith("/Redirect;")) continue;
                    redirects++;
                    String invocation = (String) value((AnnotationNode) value(annotation, "at"), "target");
                    int hits = 0;
                    for (AbstractInsnNode instruction : matched.instructions.toArray()) {
                        if (!(instruction instanceof MethodInsnNode)) continue;
                        MethodInsnNode call = (MethodInsnNode) instruction;
                        if (invocation.equals("L" + call.owner + ";" + call.name + call.desc)) hits++;
                    }
                    check(hits == 1 && Integer.valueOf(1).equals(value(annotation, "require")), "only the preview recipe lookup is redirected");
                }
            }
            check(redirects == 1, "one narrow recipe lookup redirect");
        }
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (InputStream input = jar.getInputStream(jar.getJarEntry(name))) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int length;
            while ((length = input.read(buffer)) != -1) data.write(buffer, 0, length);
            byte[] bytes = data.toByteArray();
            // Inspect the modern Cleanroom class using the build's ASM 5;
            // only this in-memory copy's version is normalized, never the JAR.
            if (((bytes[6] & 255) << 8 | bytes[7] & 255) > 52) { bytes[6] = 0; bytes[7] = 52; }
            ClassNode result = new ClassNode();
            new ClassReader(bytes).accept(result, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return result;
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
