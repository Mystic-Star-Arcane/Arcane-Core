package com.arcanecore.compat.energizexp;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.IForgeRegistryEntry;

/** Identifies the EnerGizeXP content disabled by Arcane Core. */
public final class EnerGizeXPDisabledContent {
    private static final String DOMAIN = "energizexp";

    private EnerGizeXPDisabledContent() {
    }

    public static boolean isDisabled(Object value) {
        if (value instanceof ItemStack) {
            return isDisabled(((ItemStack) value).getItem());
        }
        if (value instanceof Item) {
            return isDisabled(((Item) value).getRegistryName());
        }
        if (value instanceof Block) {
            return isDisabled(((Block) value).getRegistryName());
        }
        if (value instanceof IForgeRegistryEntry) {
            return isDisabled(((IForgeRegistryEntry<?>) value).getRegistryName());
        }
        return false;
    }

    public static boolean isDisabled(ResourceLocation id) {
        if (id == null || !DOMAIN.equals(id.getResourceDomain())) {
            return false;
        }
        String path = id.getResourcePath();
        return "lead_ore".equals(path)
                || "lead_ingot".equals(path)
                || "iron_gear".equals(path)
                || "lead_block".equals(path)
                || "machine_casing".equals(path);
    }
}
