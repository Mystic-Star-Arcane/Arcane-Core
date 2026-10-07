package com.arcanecore.compat.energizexp;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraftforge.client.model.ModelLoader;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    private EnerGizeXPClientCompat() {
    }

    public static void registerUltimateModel() {
        Block block = EnerGizeXPConvertorCompat.getUltimateBlock();
        if (block != null) {
            // Item model registration does not register a block's state
            // mapper.  Ultimate is registered after EnerGizeXP's static block
            // list, so explicitly install the normal property-based mapper.
            ModelLoader.setCustomStateMapper(block, new StateMap.Builder().build());
        }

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
