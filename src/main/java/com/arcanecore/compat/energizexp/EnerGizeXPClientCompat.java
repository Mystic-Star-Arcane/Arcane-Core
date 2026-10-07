package com.arcanecore.compat.energizexp;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;

import java.util.Map;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    private EnerGizeXPClientCompat() {
    }

    public static void registerUltimateModel() {
        Block block = EnerGizeXPConvertorCompat.getUltimateBlock();
        if (block != null) {
            // The dynamically-created block can have a registry name that is
            // different from the asset namespace.  StateMap derives the model
            // location from that registry name, so bind every state explicitly
            // to the model supplied by EnerGizeXP.
            ModelLoader.setCustomStateMapper(block, new StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                    return new ModelResourceLocation(
                            new ResourceLocation("energizexp", "xpconv_ultimate"),
                            variant(state));
                }
            });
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

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String variant(IBlockState state) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<IProperty<?>, Comparable<?>> entry : state.getProperties().entrySet()) {
            if (result.length() > 0) {
                result.append(',');
            }
            result.append(entry.getKey().getName());
            result.append('=');
            IProperty property = entry.getKey();
            result.append(property.getName(entry.getValue()));
        }
        return result.length() == 0 ? "normal" : result.toString();
    }
}
