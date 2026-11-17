package com.arcanecore.compat.ffd;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;

import java.util.List;
import java.util.Random;

/** Replaces coal items, not the already-computed vanilla drop quantities. */
public final class RawCoalDropCompat {
    private RawCoalDropCompat() {
    }

    public static void replaceCoalDrops(ItemStack ore, List<ItemStack> drops,
                                        Item rawCoal, Item bituminousCoal,
                                        boolean silkTouch, Random random) {
        if (silkTouch || !isCoalOre(ore)) {
            return;
        }
        Item replacement = null;
        for (int i = 0; i < drops.size(); i++) {
            ItemStack drop = drops.get(i);
            if (!drop.isEmpty() && drop.getMetadata() == 0
                    && (drop.getItem() == Items.COAL || drop.getItem() == rawCoal)) {
                if (replacement == null) {
                    replacement = selectDrop(ore, rawCoal, bituminousCoal, random);
                    if (replacement == null || replacement == Items.AIR) {
                        return;
                    }
                }
                drops.set(i, new ItemStack(replacement, drop.getCount(), 0));
            }
        }
    }

    private static Item selectDrop(ItemStack ore, Item rawCoal, Item bituminousCoal, Random random) {
        ResourceLocation id = ore.getItem().getRegistryName();
        if (id != null && "minecraft:coal_ore".equals(id.toString())) {
            return bituminousCoal;
        }
        if (id != null && "deepslate_coal_ore".equals(id.getResourcePath())) {
            if (rawCoal == null || rawCoal == Items.AIR
                    || bituminousCoal == null || bituminousCoal == Items.AIR) {
                return null;
            }
            // Roll once per ore, preserving all of its existing Fortune-adjusted drops.
            return random.nextInt(4) < 3 ? rawCoal : bituminousCoal;
        }
        return rawCoal;
    }

    private static boolean isCoalOre(ItemStack ore) {
        if (ore != null && !ore.isEmpty()) {
            for (int id : OreDictionary.getOreIDs(ore)) {
                if ("oreCoal".equals(OreDictionary.getOreName(id))) {
                    return true;
                }
            }
        }
        return false;
    }
}
