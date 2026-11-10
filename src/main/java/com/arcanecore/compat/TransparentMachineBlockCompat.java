package com.arcanecore.compat;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.IForgeRegistry;

/** Identifies machine blocks that use AE2-style non-opaque block rendering. */
public final class TransparentMachineBlockCompat {
    private static final ResourceLocation NUCLEARCRAFT_BIN = new ResourceLocation("nuclearcraft:bin");
    private static final ResourceLocation AE2FC_FLUID_ASSEMBLER = new ResourceLocation("ae2fc:fluid_assembler");
    private static final ResourceLocation ARCANE_CORE_XP_CONV_ULTIMATE = new ResourceLocation("arcane_core:xpconv_ultimate");
    private static final ResourceLocation ENERGIZEXP_XP_CONV_BASIC = new ResourceLocation("energizexp:xpconv_basic");
    private static final ResourceLocation ENERGIZEXP_XP_CONV_ADVANCED = new ResourceLocation("energizexp:xpconv_advanced");
    private static final ResourceLocation ENERGIZEXP_XP_CONV_ELITE = new ResourceLocation("energizexp:xpconv_elite");
    private static final ResourceLocation[] TARGETS = {
            NUCLEARCRAFT_BIN, AE2FC_FLUID_ASSEMBLER, ARCANE_CORE_XP_CONV_ULTIMATE,
            ENERGIZEXP_XP_CONV_BASIC, ENERGIZEXP_XP_CONV_ADVANCED, ENERGIZEXP_XP_CONV_ELITE
    };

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
        return registryName != null && isTarget(registryName);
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
        return registryName != null && isXpConverter(registryName);
    }

    /** Set the same opacity as the previous per-query injections, once per block. */
    public static void configureLightOpacity(IForgeRegistry<Block> registry) {
        for (ResourceLocation id : TARGETS) {
            // Forge's block registry returns its default (air) for absent IDs.
            if (!registry.containsKey(id)) {
                continue;
            }
            Block block = registry.getValue(id);
            if (block != null) {
                block.setLightOpacity(1);
            }
        }
    }

    private static boolean isXpConverter(ResourceLocation registryName) {
        return ARCANE_CORE_XP_CONV_ULTIMATE.equals(registryName)
                || ENERGIZEXP_XP_CONV_BASIC.equals(registryName)
                || ENERGIZEXP_XP_CONV_ADVANCED.equals(registryName)
                || ENERGIZEXP_XP_CONV_ELITE.equals(registryName);
    }

    private static boolean isTarget(ResourceLocation registryName) {
        return NUCLEARCRAFT_BIN.equals(registryName)
                || AE2FC_FLUID_ASSEMBLER.equals(registryName)
                || ARCANE_CORE_XP_CONV_ULTIMATE.equals(registryName)
                || ENERGIZEXP_XP_CONV_BASIC.equals(registryName)
                || ENERGIZEXP_XP_CONV_ADVANCED.equals(registryName)
                || ENERGIZEXP_XP_CONV_ELITE.equals(registryName);
    }
}
