package com.arcanecore.compat.ffd;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.ResourceLocation;

/** Disables raw coal's vanilla smelting without changing its machine recipes. */
public final class RawCoalRecipeCompat {
    private static final ResourceLocation RAW_COAL =
            new ResourceLocation("farmers_future_delight", "raw_coal");

    private RawCoalRecipeCompat() {
    }

    public static boolean isRawCoal(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && RAW_COAL.equals(stack.getItem().getRegistryName());
    }

    public static void configure() {
        FurnaceRecipes.instance().getSmeltingList().keySet().removeIf(RawCoalRecipeCompat::isRawCoal);
    }
}
