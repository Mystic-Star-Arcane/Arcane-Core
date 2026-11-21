package com.arcanecore.compat.cogwork;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Uses the same configured ResourceHandler as UniDict's own machine integrations. */
public final class CogworkUniDict {
    private static final Logger LOG = LogManager.getLogger("Arcane Core / Cogwork UniDict");
    private static final ConcurrentMap<Item, ConcurrentMap<Integer, ItemStack>> CACHE = new ConcurrentHashMap<>();
    private static volatile Backend backend;

    private CogworkUniDict() { }

    /** Called after UniDict init, and refreshed after all load-complete recipe changes. */
    public static void initialize() {
        try {
            Class<?> unidict = Class.forName("wanion.unidict.UniDict");
            Object handler = unidict.getMethod("getResourceHandler").invoke(null);
            if (handler == null) return;
            backend = new Backend(handler, handler.getClass().getMethod("getMainItemStack", ItemStack.class));
            CACHE.clear();
        } catch (ReflectiveOperationException | LinkageError error) {
            backend = null;
            LOG.error("Cannot initialize Cogwork Bridge material unification", error);
        }
    }

    public static ItemStack unify(ItemStack stack) {
        Backend current = backend;
        if (current == null || stack == null || stack.isEmpty()) return stack;
        ResourceLocation name = stack.getItem().getRegistryName();
        if (name == null || !"cogworkbridge".equals(name.getResourceDomain()) || inProgress(stack)) return stack;
        ItemStack standard = CACHE.computeIfAbsent(stack.getItem(), item -> new ConcurrentHashMap<>())
                .computeIfAbsent(stack.getMetadata(), meta -> current.resolve(stack));
        if (standard.getItem() == stack.getItem() && standard.getMetadata() == stack.getMetadata()) return stack;
        ItemStack result = standard.copy();
        result.setCount(stack.getCount());
        // UniDict copies count and meta but omits NBT. Keep custom names and other item data.
        if (stack.hasTagCompound()) result.setTagCompound(stack.getTagCompound().copy());
        return result;
    }

    public static List<ItemStack> unify(List<ItemStack> stacks) {
        List<ItemStack> result = null;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack original = stacks.get(i);
            ItemStack standard = unify(original);
            if (standard != original) {
                if (result == null) result = new ArrayList<>(stacks);
                result.set(i, standard);
            }
        }
        return result == null ? stacks : result;
    }

    private static boolean inProgress(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && (tag.hasKey("CogworkBridgeAssembly") || tag.hasKey("AssemblyStep")
                || tag.hasKey("ObsidianSheetPresses"));
    }

    private static final class Backend {
        private final Object handler;
        private final Method mainItem;

        private Backend(Object handler, Method mainItem) {
            this.handler = handler;
            this.mainItem = mainItem;
        }

        private ItemStack resolve(ItemStack original) {
            ItemStack probe = new ItemStack(original.getItem(), 1, original.getMetadata());
            try {
                Object result = mainItem.invoke(handler, probe);
                if (result instanceof ItemStack && !((ItemStack) result).isEmpty()) {
                    ItemStack standard = ((ItemStack) result).copy();
                    standard.setCount(1);
                    return standard;
                }
            } catch (ReflectiveOperationException error) {
                LOG.error("Cannot unify Cogwork Bridge material {}", original.getItem().getRegistryName(), error);
            }
            return probe;
        }
    }
}
