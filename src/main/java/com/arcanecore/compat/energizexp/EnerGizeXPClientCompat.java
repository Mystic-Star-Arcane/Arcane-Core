package com.arcanecore.compat.energizexp;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    private EnerGizeXPClientCompat() {
    }

    public static void registerUltimateModel() {
        Item item = EnerGizeXPConvertorCompat.getUltimateItem();
        if (item != null) {
            ModelLoader.setCustomModelResourceLocation(
                    item,
                    0,
                    new ModelResourceLocation(
                            new ResourceLocation("energizexp", "xpconv_ultimate"),
                            "inventory"));
        }
    }
}
