package com.arcanecore.compat.height;

/** Identifies the installed height provider without loading its classes. */
public enum HeightBackend {
    CAVE_BIOMES,
    FARMERS_FUTURE_DELIGHT,
    VANILLA;

    public static final String CAVE_BIOMES_API =
            "net/celestiald/cavebiomes/api/WorldHeightAPI.class";
    public static final String FFD_HEIGHT_HOOKS =
            "xy177/farmersfuturedelight/core/FFDHeightHooks.class";
    public static final String CAVES_NOT_CLIFFS =
            "net/celestiald/cavesnotcliffs/core/CavesNotCliffsCorePlugin.class";

    public static HeightBackend choose(boolean caveBiomes, boolean ffd) {
        return caveBiomes ? CAVE_BIOMES : ffd ? FARMERS_FUTURE_DELIGHT : VANILLA;
    }

    /** Safe during early class transformation, before Forge's mod list exists. */
    public static HeightBackend detect(ClassLoader loader) {
        return choose(hasResource(loader, CAVE_BIOMES_API),
                hasResource(loader, FFD_HEIGHT_HOOKS));
    }

    /** Keeps Caves-specific injections away from FFD and vanilla worlds. */
    public static boolean shouldApplyMixin(String name, boolean caveBiomes,
            boolean ffd, boolean cavesNotCliffs) {
        if (!name.contains(".CaveBiomes") && !name.contains(".CavesNotCliffs")) {
            return true;
        }
        if (choose(caveBiomes, ffd) != CAVE_BIOMES) {
            return false;
        }
        if (name.contains(".CavesNotCliffs") && !cavesNotCliffs) {
            return false;
        }
        // FFD applies the same EntityBoat sentinel fix at the coremod stage.
        return !name.endsWith(".CaveBiomesFluidloggedBoatMixin") || !ffd;
    }

    public static boolean hasResource(ClassLoader loader, String resource) {
        return loader != null && loader.getResource(resource) != null;
    }
}
