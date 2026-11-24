package com.arcanecore.compat.startup;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Avoids repeated full crafting-registry scans while Cogwork builds compacting previews. */
public final class StartupCraftingLookup {
    private static final ThreadLocal<Scope> ACTIVE = new ThreadLocal<>();

    private StartupCraftingLookup() { }

    public static <T> T during(Supplier<T> buildPreviews) {
        Scope previous = ACTIVE.get();
        Scope current = new Scope();
        ACTIVE.set(current);
        long started = System.nanoTime();
        try {
            return buildPreviews.get();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
            LogManager.getLogger("Arcane Core / Startup").info(
                    "Cogwork compacting preview: {} lookups, {} registry scans, {} cache hits, {} ms",
                    current.lookups, current.scans, current.lookups - current.scans,
                    (System.nanoTime() - started) / 1_000_000L);
        }
    }

    public static IRecipe find(InventoryCrafting grid, World world, Supplier<IRecipe> original) {
        Scope scope = ACTIVE.get();
        if (scope == null || world != null) return original.get();
        scope.lookups++;
        Map<NBTTagCompound, IRecipe> cache = scope.recipes;
        NBTTagCompound key = new NBTTagCompound();
        key.setInteger("width", grid.getWidth());
        key.setInteger("height", grid.getHeight());
        NBTTagList slots = new NBTTagList();
        for (int i = 0; i < grid.getSizeInventory(); i++) {
            // Serialization retains item, metadata, count, NBT and Forge
            // capabilities; the key never references mutable inventory stacks.
            ItemStack stack = grid.getStackInSlot(i);
            NBTTagCompound slot = stack.serializeNBT().copy();
            // Vanilla persists count/damage as byte/short. Custom inventories
            // may exceed those ranges, so keep the full values in this key.
            slot.setInteger("exactCount", stack.getCount());
            slot.setInteger("exactDamage", stack.getItemDamage());
            slots.appendTag(slot);
        }
        key.setTag("slots", slots);
        if (cache.containsKey(key)) return cache.get(key);
        scope.scans++;
        IRecipe recipe = original.get();
        cache.put(key, recipe);
        return recipe;
    }

    private static final class Scope {
        private final Map<NBTTagCompound, IRecipe> recipes = new HashMap<>();
        private int lookups;
        private int scans;
    }
}
