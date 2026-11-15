package com.arcanecore.compat.immersiveengineering;

import appeng.util.InventoryAdaptor;
import blusunrize.immersiveengineering.common.blocks.TileEntityMultiblockPart;
import com.arcanecore.mixin.AE2FluidCraftImmersiveInsertionMixin;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.jar.JarFile;

/** Checks the installed AE2FC dispatch contract and executes the constructor hook without a game. */
public final class AE2FluidCraftInsertionSmokeTest {
    private static final String TARGET = "com/glodblock/github/inventory/FluidConvertingInventoryAdaptor";

    public static void main(String[] args) throws Exception {
        check(args.length == 1, "pass the installed AE2FC jar");
        verifyInstalledContract(args[0]);
        Bootstrap.register();

        InputPart master = new InputPart();
        InputPart part = new InputPart();
        part.controller = master;
        InventoryAdaptor routed = applyHook(part, null);
        ItemStack input = new ItemStack(Items.IRON_INGOT, 9);
        check(routed != null && routed.hasSlots(), "AE2FC obtains input on a part with no native port");
        check(routed.simulateAdd(input).isEmpty() && master.insertionHandler.getStackInSlot(0).isEmpty(),
                "AE2FC task acceptance does not consume inputs");
        check(routed.addItems(input).isEmpty() && master.insertionHandler.getStackInSlot(0).getCount() == 9,
                "AE2FC actual delivery reaches master");
        check(part.insertionHandler.getStackInSlot(0).isEmpty() && input.getCount() == 9,
                "no dummy inventory or caller stack mutation");

        ItemStackHandler oldPort = new ItemStackHandler(1);
        InventoryAdaptor original = new InsertionDelegatingAdaptor(oldPort, null);
        InventoryAdaptor outputSide = applyHook(part, original);
        check(outputSide.addItems(input).isEmpty() && oldPort.getStackInSlot(0).isEmpty(),
                "AE2FC output position inserts into master, not the old output handler");
        check(outputSide.removeItems(64, ItemStack.EMPTY, null).isEmpty(), "no remote extraction introduced");
        check(applyHook(new TileEntity() {}, original) == original, "unrelated AE2FC target unchanged");
        part.formed = false;
        check(applyHook(part, original) == original, "unformed target unchanged");
        System.out.println("Installed AE2FC redirect/constructor contract and multiblock item delegate passed.");
    }

    private static InventoryAdaptor applyHook(TileEntity tile, InventoryAdaptor original) throws Exception {
        AE2FluidCraftImmersiveInsertionMixin instance = new AE2FluidCraftImmersiveInsertionMixin() {};
        Field provider = AE2FluidCraftImmersiveInsertionMixin.class.getDeclaredField("facingTE");
        Field items = AE2FluidCraftImmersiveInsertionMixin.class.getDeclaredField("invItems");
        provider.setAccessible(true);
        items.setAccessible(true);
        provider.set(instance, tile);
        items.set(instance, original);
        Method hook = AE2FluidCraftImmersiveInsertionMixin.class.getDeclaredMethod(
                "arcaneCore$routeMultiblockItems", CallbackInfo.class);
        hook.setAccessible(true);
        hook.invoke(instance, new CallbackInfo("<init>", false));
        return (InventoryAdaptor) items.get(instance);
    }

    private static void verifyInstalledContract(String jarPath) throws Exception {
        ClassNode target;
        ClassNode redirects;
        try (JarFile jar = new JarFile(jarPath)) {
            target = read(jar.getInputStream(jar.getJarEntry(TARGET + ".class")));
            redirects = read(jar.getInputStream(jar.getJarEntry(
                    "com/glodblock/github/coremod/mixin/ae2/MixinDualityInterface.class")));
        }
        check(hasField(target, "invItems", "Lappeng/util/InventoryAdaptor;")
                && hasField(target, "facingTE", "Lnet/minecraftforge/common/capabilities/ICapabilityProvider;"),
                "installed constructor delegate fields match shadows");
        boolean redirected = false;
        for (MethodNode method : redirects.methods) {
            redirected |= calls(method, TARGET, "wrap");
        }
        check(redirected, "installed ME interface bypasses the vanilla adaptor factory");
        for (String method : new String[] {"simulateAdd", "addItems", "containsItems", "hasSlots"}) {
            boolean found = false;
            for (MethodNode candidate : target.methods) {
                found |= method.equals(candidate.name)
                        && calls(candidate, "appeng/util/InventoryAdaptor", method);
            }
            check(found, "installed AE2FC " + method + " uses the item delegate");
        }
        ClassNode mixin = read(AE2FluidCraftImmersiveInsertionMixin.class.getResourceAsStream(
                "/com/arcanecore/mixin/AE2FluidCraftImmersiveInsertionMixin.class"));
        boolean matched = false;
        for (MethodNode hook : mixin.methods) {
            if (hook.visibleAnnotations == null) {
                continue;
            }
            for (AnnotationNode annotation : hook.visibleAnnotations) {
                if (!"Lorg/spongepowered/asm/mixin/injection/Inject;".equals(annotation.desc)) {
                    continue;
                }
                for (int i = 0; i < annotation.values.size(); i += 2) {
                    if ("method".equals(annotation.values.get(i))) {
                        for (Object selector : (List<?>) annotation.values.get(i + 1)) {
                            for (MethodNode constructor : target.methods) {
                                matched |= selector.equals(constructor.name + constructor.desc);
                            }
                        }
                    }
                }
            }
        }
        check(matched, "constructor injection selector matches installed AE2FC bytecode");
    }

    private static boolean hasField(ClassNode node, String name, String descriptor) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name) && descriptor.equals(field.desc)) {
                return true;
            }
        }
        return false;
    }

    private static boolean calls(MethodNode node, String owner, String name) {
        for (AbstractInsnNode instruction : node.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (owner.equals(call.owner) && name.equals(call.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static ClassNode read(InputStream source) throws Exception {
        try (InputStream stream = source) {
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }

    public static final class InputPart extends TileEntityMultiblockPart {
        private final IItemHandler insertionHandler = new ItemStackHandler(1);
    }
}
