package com.arcanecore.mixin;

import java.lang.ref.WeakReference;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches the immutable native biome-manager lookup used by terrain surface
 * rules and virtual-biome projection. The cache is thread-local because
 * prestarted terrain columns and render queries can use different threads.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.V118BiomeManager",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsBiomeManagerCacheMixin {
    @Unique
    private static final int arcane$cacheBits = 12;
    @Unique
    private static final int arcane$cacheSize = 1 << arcane$cacheBits;
    @Unique
    private static final int arcane$cacheMask = arcane$cacheSize - 1;

    @Unique
    private static final ThreadLocal<ArcaneBiomeManagerCache> arcane$cache =
            new ThreadLocal<ArcaneBiomeManagerCache>() {
                @Override
                protected ArcaneBiomeManagerCache initialValue() {
                    return new ArcaneBiomeManagerCache();
                }
            };

    @Inject(
            method = "getBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane$readBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (blockY < -64 || blockY > 320) {
            return;
        }
        ArcaneBiomeManagerCache cache = arcane$cache.get();
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        WeakReference<Object> owner = cache.owners[slot];
        if (owner != null && owner.get() == this && cache.keys[slot] == key) {
            Object value = cache.values[slot];
            if (value != null) {
                cir.setReturnValue(value);
            }
        }
    }

    @Inject(
            method = "getBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("RETURN"),
            remap = false,
            require = 0
    )
    private void arcane$writeBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (blockY < -64 || blockY > 320) {
            return;
        }
        Object value = cir.getReturnValue();
        if (value == null) {
            return;
        }
        ArcaneBiomeManagerCache cache = arcane$cache.get();
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        cache.values[slot] = value;
        cache.owners[slot] = new WeakReference<Object>(this);
        cache.keys[slot] = key;
    }

    @Unique
    private static long arcane$pack(int blockX, int blockY, int blockZ) {
        return (((long) blockX & 0x03ffffffL) << 36)
                | (((long) blockZ & 0x03ffffffL) << 10)
                | ((long) (blockY + 64) & 0x03ffL);
    }

    @Unique
    private static int arcane$slot(long key) {
        long hash = key * -7046029254386353131L;
        hash ^= hash >>> 33;
        hash *= -49064778989728563L;
        hash ^= hash >>> 29;
        return ((int) hash) & arcane$cacheMask;
    }

    @Unique
    private static final class ArcaneBiomeManagerCache {
        private final long[] keys = new long[arcane$cacheSize];
        @SuppressWarnings("unchecked")
        private final WeakReference<Object>[] owners =
                (WeakReference<Object>[]) new WeakReference<?>[arcane$cacheSize];
        private final Object[] values = new Object[arcane$cacheSize];
    }
}
