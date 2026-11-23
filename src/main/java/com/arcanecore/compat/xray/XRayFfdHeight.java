package com.arcanecore.compat.xray;

import net.minecraft.launchwrapper.Launch;
import net.minecraft.world.World;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** XRay uses FFD only; no FFD leaves vanilla dimensions at 0..255. */
public final class XRayFfdHeight {
    private static final String HOOKS = "xy177.farmersfuturedelight.core.FFDHeightHooks";
    private static final MethodHandle[] BOUNDS = resolve();

    private XRayFfdHeight() { }

    public static int minY(World world) {
        return read(0, world, 0);
    }

    public static int maxYExclusive(World world) {
        return read(1, world, 256);
    }

    private static int read(int index, World world, int vanilla) {
        if (world == null || BOUNDS == null) return vanilla;
        try {
            return (int) BOUNDS[index].invokeExact(world);
        } catch (Throwable error) {
            throw new IllegalStateException("Could not query FFD's XRay height bounds", error);
        }
    }

    private static MethodHandle[] resolve() {
        ClassLoader loader = Launch.classLoader == null
                ? XRayFfdHeight.class.getClassLoader() : Launch.classLoader;
        if (loader.getResource(HOOKS.replace('.', '/') + ".class") == null) return null;
        try {
            Class<?> hooks = Class.forName(HOOKS, false, loader);
            MethodType signature = MethodType.methodType(int.class, World.class);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            return new MethodHandle[]{lookup.findStatic(hooks, "minY", signature),
                    lookup.findStatic(hooks, "maxYExclusive", signature)};
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not initialize FFD's XRay height integration", error);
        }
    }
}
