package net.minecraftforge.fml.common;

import java.util.Collections;
import java.util.Set;

/** Test-only runtime mod list; never packaged into the mod. */
public final class Loader {
    private static Set<String> loaded = Collections.emptySet();

    public static void setLoaded(Set<String> mods) {
        loaded = mods;
    }

    public static boolean isModLoaded(String id) {
        return loaded.contains(id);
    }
}
