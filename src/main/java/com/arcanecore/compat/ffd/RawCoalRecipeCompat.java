package com.arcanecore.compat.ffd;

import cofh.thermalexpansion.util.managers.machine.PulverizerManager;
import cofh.thermalexpansion.util.managers.machine.PulverizerManager.PulverizerRecipe;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

/** Overrides only raw coal's vanilla smelting and Thermal pulverizer recipes. */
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
        Item raw = ForgeRegistries.ITEMS.getValue(RAW_COAL);
        if (raw == null || raw == Items.AIR) {
            return;
        }
        ItemStack input = new ItemStack(raw);
        ItemStack dust = ItemStack.EMPTY;
        for (ItemStack candidate : OreDictionary.getOres("dustCoal")) {
            if (!candidate.isEmpty()) {
                dust = candidate.copy();
                dust.setCount(1);
                break;
            }
        }
        if (dust.isEmpty()) {
            return;
        }
        PulverizerRecipe previous = PulverizerManager.getRecipe(input);
        int energy = previous == null ? 4000 : previous.getEnergy();
        PulverizerManager.removeRecipe(input);
        PulverizerManager.addRecipe(energy, input, dust, ItemStack.EMPTY, 0);
    }
}
