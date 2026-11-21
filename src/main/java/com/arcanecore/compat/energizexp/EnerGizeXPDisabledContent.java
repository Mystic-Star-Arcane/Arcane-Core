package com.arcanecore.compat.energizexp;

import com.google.gson.JsonElement;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.IForgeRegistryEntry;

import java.util.Map;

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
        return isDisabledPath(id.getResourcePath());
    }

    /** Check raw recipe JSON before Forge resolves ingredients to registered items. */
    public static boolean containsDisabledItem(JsonElement json, String defaultDomain) {
        if (json == null || json.isJsonNull()) return false;
        if (json.isJsonArray()) {
            for (JsonElement child : json.getAsJsonArray()) {
                if (containsDisabledItem(child, defaultDomain)) return true;
            }
        } else if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                JsonElement value = entry.getValue();
                if (("item".equals(entry.getKey()) || "result".equals(entry.getKey()))
                        && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    String name = value.getAsString();
                    int separator = name.indexOf(':');
                    String domain = separator < 0 ? defaultDomain : name.substring(0, separator);
                    String path = separator < 0 ? name : name.substring(separator + 1);
                    if (DOMAIN.equals(domain) && isDisabledPath(path)) return true;
                }
                if (containsDisabledItem(value, defaultDomain)) return true;
            }
        }
        return false;
    }

    private static boolean isDisabledPath(String path) {
        return "lead_ore".equals(path)
                || "lead_ingot".equals(path)
                || "iron_gear".equals(path)
                || "lead_block".equals(path)
                || "machine_casing".equals(path);
    }
}
