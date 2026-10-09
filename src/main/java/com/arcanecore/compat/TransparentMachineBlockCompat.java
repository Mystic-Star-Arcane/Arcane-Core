package com.arcanecore.compat;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

/** Identifies machine blocks that use AE2-style non-opaque block rendering. */
public final class TransparentMachineBlockCompat {
    private static final String NUCLEARCRAFT_BIN = "nuclearcraft:bin";
    private static final String AE2FC_FLUID_ASSEMBLER = "ae2fc:fluid_assembler";
    private static final String ARCANE_CORE_XP_CONV_ULTIMATE = "arcane_core:xpconv_ultimate";
    private static final String ENERGIZEXP_XP_CONV_BASIC = "energizexp:xpconv_basic";
    private static final String ENERGIZEXP_XP_CONV_ADVANCED = "energizexp:xpconv_advanced";
    private static final String ENERGIZEXP_XP_CONV_ELITE = "energizexp:xpconv_elite";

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

    /**
     * Returns whether this is one of the XP converter blocks whose gameplay
     * properties are intentionally kept identical to vanilla iron blocks.
     *
     * This is deliberately separate from {@link #isTarget(Block)} because the
     * latter also includes the NuclearCraft bin and AE2FC fluid assembler,
     * which must not inherit XP converter drops or tool requirements.
     */
    public static boolean isXpConverter(IBlockState state) {
        return state != null && isXpConverter(state.getBlock());
    }

    public static boolean isXpConverter(Block block) {
        if (block == null) {
            return false;
        }
        ResourceLocation registryName = block.getRegistryName();
        return registryName != null && isXpConverter(registryName.toString());
    }

    private static boolean isXpConverter(String registryName) {
        return ARCANE_CORE_XP_CONV_ULTIMATE.equals(registryName)
                || ENERGIZEXP_XP_CONV_BASIC.equals(registryName)
                || ENERGIZEXP_XP_CONV_ADVANCED.equals(registryName)
                || ENERGIZEXP_XP_CONV_ELITE.equals(registryName);
    }

    private static boolean isTarget(String registryName) {
        return NUCLEARCRAFT_BIN.equals(registryName)
                || AE2FC_FLUID_ASSEMBLER.equals(registryName)
                || ARCANE_CORE_XP_CONV_ULTIMATE.equals(registryName)
                || ENERGIZEXP_XP_CONV_BASIC.equals(registryName)
                || ENERGIZEXP_XP_CONV_ADVANCED.equals(registryName)
                || ENERGIZEXP_XP_CONV_ELITE.equals(registryName);
    }
}
