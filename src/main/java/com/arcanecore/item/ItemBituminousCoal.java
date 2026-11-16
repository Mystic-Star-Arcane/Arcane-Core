package com.arcanecore.item;

import com.arcanecore.ArcaneCore;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class ItemBituminousCoal extends Item {
    public ItemBituminousCoal() {
        setRegistryName(ArcaneCore.MOD_ID, "bituminous_coal");
        setUnlocalizedName(ArcaneCore.MOD_ID + ".bituminous_coal");
        setCreativeTab(CreativeTabs.MATERIALS);
    }

    @Override
    public int getItemBurnTime(ItemStack stack) {
        return 2400; // Twelve vanilla furnace operations at 200 ticks each.
    }
}
