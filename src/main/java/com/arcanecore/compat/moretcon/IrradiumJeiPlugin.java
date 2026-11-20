package com.arcanecore.compat.moretcon;

import com.arcanecore.compat.ModCompat;
import com.arcanecore.compat.OptionalMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/** Hides the disabled ore without removing its registry entry or other Irradium items. */
@JEIPlugin
public final class IrradiumJeiPlugin implements IModPlugin {
    @Override
    public void register(IModRegistry registry) {
        if (!ModCompat.loaded(OptionalMod.MORE_TCON)) return;
        Item ore = ForgeRegistries.ITEMS.getValue(new ResourceLocation("moretcon", "oreirradium"));
        if (ore != null && ore != Items.AIR) {
            registry.getJeiHelpers().getIngredientBlacklist()
                    .addIngredientToBlacklist(new ItemStack(ore));
        }
    }
}
