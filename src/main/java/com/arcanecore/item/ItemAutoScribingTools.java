package com.arcanecore.item;

import com.arcanecore.ArcaneCore;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

public final class ItemAutoScribingTools extends Item {
    public static final String REGISTRY_NAME = "atuo_scribing_tools";
    public static final int MAX_DURABILITY = 100;

    public ItemAutoScribingTools() {
        setRegistryName(new ResourceLocation(ArcaneCore.MOD_ID, REGISTRY_NAME));
        setUnlocalizedName(ArcaneCore.MOD_ID + "." + REGISTRY_NAME);
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(1);
        setMaxDamage(MAX_DURABILITY);
        setNoRepair();
    }

    public static int getRemainingDurability(ItemStack stack) {
        return Math.max(0, MAX_DURABILITY - Math.min(MAX_DURABILITY, stack.getItemDamage()));
    }

    public static boolean isOurStack(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == ArcaneCore.AUTO_SCRIBING_TOOLS;
    }

    public static void fullyRepair(ItemStack stack) {
        if (isOurStack(stack)) {
            stack.setItemDamage(0);
        }
    }
}
