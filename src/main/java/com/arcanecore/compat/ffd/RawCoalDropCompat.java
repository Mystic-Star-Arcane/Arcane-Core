package com.arcanecore.compat.ffd;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.util.List;

/** Replaces coal items, not the already-computed vanilla drop quantities. */
public final class RawCoalDropCompat {
    private RawCoalDropCompat() {
    }

    public static void replaceCoalDrops(ItemStack ore, List<ItemStack> drops,
                                        Item rawCoal, boolean silkTouch) {
        if (silkTouch || rawCoal == null || rawCoal == Items.AIR || !isCoalOre(ore)) {
            return;
        }
        for (int i = 0; i < drops.size(); i++) {
            ItemStack drop = drops.get(i);
            if (!drop.isEmpty() && drop.getItem() == Items.COAL && drop.getMetadata() == 0) {
                drops.set(i, new ItemStack(rawCoal, drop.getCount(), 0));
            }
        }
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
