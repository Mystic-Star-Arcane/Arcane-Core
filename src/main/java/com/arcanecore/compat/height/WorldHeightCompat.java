package com.arcanecore.compat.height;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.world.World;

/** Reads height bounds from the selected provider without a hard mod dependency. */
public final class WorldHeightCompat {
    private static final Access ACCESS = resolve();

    private WorldHeightCompat() {
    }

    public static int minY(World world) {
        return invoke(ACCESS.minY, world);
    }

    /** The returned upper bound is exclusive. */
    public static int maxYExclusive(World world) {
        return invoke(ACCESS.maxYExclusive, world);
    }

    private static int invoke(MethodHandle handle, World world) {
        try {
            return (int) handle.invokeExact(world);
        } catch (Throwable error) {
            throw new IllegalStateException("Could not query " + ACCESS.backend
                    + " world height", error);
        }
    }

    private static Access resolve() {
        ClassLoader loader = Launch.classLoader != null
                ? Launch.classLoader : WorldHeightCompat.class.getClassLoader();
        HeightBackend backend = HeightBackend.detect(loader);
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodType withWorld = MethodType.methodType(int.class, World.class);
            if (backend == HeightBackend.CAVE_BIOMES) {
                Class<?> api = Class.forName(
                        "net.celestiald.cavebiomes.api.WorldHeightAPI", false, loader);
                MethodType noArgs = MethodType.methodType(int.class);
                MethodHandle min = lookup.findStatic(api, "getMinY", noArgs);
                MethodHandle max = lookup.findStatic(api, "getMaxY", noArgs);
                return new Access(backend,
                        MethodHandles.dropArguments(min, 0, World.class),
                        MethodHandles.dropArguments(max, 0, World.class));
            }
            if (backend == HeightBackend.FARMERS_FUTURE_DELIGHT) {
                Class<?> hooks = Class.forName(
                        "xy177.farmersfuturedelight.core.FFDHeightHooks", false, loader);
                return new Access(backend, lookup.findStatic(hooks, "minY", withWorld),
                        lookup.findStatic(hooks, "maxYExclusive", withWorld));
            }
            return new Access(backend,
                    MethodHandles.dropArguments(MethodHandles.constant(int.class, 0),
                            0, World.class),
                    MethodHandles.dropArguments(MethodHandles.constant(int.class, 256),
                            0, World.class));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not initialize " + backend
                    + " world-height compatibility", error);
        }
    }

    private static final class Access {
        private final HeightBackend backend;
        private final MethodHandle minY;
        private final MethodHandle maxYExclusive;

        private Access(HeightBackend backend, MethodHandle minY, MethodHandle maxYExclusive) {
            this.backend = backend;
            this.minY = minY;
            this.maxYExclusive = maxYExclusive;
        }
    }
}
