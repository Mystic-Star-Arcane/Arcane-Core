package com.arcanecore.compat;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

/** Identifies the external machine blocks whose appearance is made translucent. */
public final class TransparentMachineBlockCompat {
    private static final String NUCLEARCRAFT_BIN = "nuclearcraft:bin";
    private static final String AE2FC_FLUID_ASSEMBLER = "ae2fc:fluid_assembler";

    private static final String NUCLEARCRAFT_BIN_TEXTURE = "nuclearcraft:blocks/bin";
    private static final String AE2FC_FLUID_ASSEMBLER_TEXTURE = "ae2fc:blocks/fluid_assembler";

    private TransparentMachineBlockCompat() {
    }

    public static boolean isTarget(IBlockState state) {
        return state != null && isTarget(state.getBlock());
    }

    public static boolean isTarget(Block block) {
        if (block == null) {
            return false;
        }
        ResourceLocation registryName = block.getRegistryName();
        return registryName != null && isTarget(registryName.toString());
    }

    private static boolean isTarget(String registryName) {
        return NUCLEARCRAFT_BIN.equals(registryName)
                || AE2FC_FLUID_ASSEMBLER.equals(registryName);
    }

    public static boolean isTargetTexture(String textureName) {
        return NUCLEARCRAFT_BIN_TEXTURE.equals(textureName)
                || AE2FC_FLUID_ASSEMBLER_TEXTURE.equals(textureName);
    }
}
