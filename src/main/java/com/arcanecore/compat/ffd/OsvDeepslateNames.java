package com.arcanecore.compat.ffd;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Registry names used by the OSV deepslate group in the migrated pack. */
public final class OsvDeepslateNames {
    private static final String OLD_BACKGROUND = "_cavesnotcliffs_deepslate";
    private static final Map<String, String> TARGETS = targets();

    private OsvDeepslateNames() {
    }

    /** Returns an FFD registry path only for an explicitly known old variant. */
    public static String targetPath(String namespace, String path) {
        if (!"osv".equals(namespace) || path == null || !path.endsWith(OLD_BACKGROUND)) {
            return null;
        }
        return TARGETS.get(path.substring(0, path.length() - OLD_BACKGROUND.length()));
    }

    private static Map<String, String> targets() {
        Map<String, String> names = new HashMap<>();
        for (String material : new String[] {
                "coal", "iron", "gold", "redstone", "lapis", "diamond", "emerald"}) {
            names.put(material + "_ore", "deepslate_" + material + "_ore");
        }
        add(names, "immersiveengineering", "aluminum", "aluminium");
        add(names, "immersiveengineering", "copper", "copper");
        add(names, "immersiveengineering", "lead", "lead");
        add(names, "immersiveengineering", "nickel", "nickel");
        add(names, "immersiveengineering", "silver", "silver");
        add(names, "immersiveengineering", "uranium", "uranium");
        for (String material : new String[] {
                "copper", "fluorite", "lead", "osmium", "tin", "uranium"}) {
            add(names, "mekanism", material, material);
        }
        for (String material : new String[] {
                "boron", "copper", "lead", "lithium", "magnesium", "thorium", "tin", "uranium"}) {
            add(names, "nuclearcraft", material, material);
        }
        for (String material : new String[] {"amber", "cinnabar"}) {
            add(names, "thaumcraft", material, material);
        }
        for (String material : new String[] {"copper", "lead", "nickel", "silver", "tin"}) {
            add(names, "thermalfoundation", material, material);
        }
        return Collections.unmodifiableMap(names);
    }

    private static void add(Map<String, String> names, String mod, String oldMaterial,
                            String ffdMaterial) {
        String target = "copper".equals(ffdMaterial) ? "deepslate_copper_ore"
                : "deepslate_compat_" + ffdMaterial + "_ore";
        names.put(mod + "_" + oldMaterial + "_ore", target);
    }
}
