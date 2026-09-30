package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches the deterministic native Caves biome sample used by terrain slicing,
 * surface projection, and decoration queries. It is thread-local because
 * generation look-ahead and client queries may run on different threads.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.V118TerrainColumnGenerator",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsVirtualBiomeAtCacheMixin {
    @Unique
    private static final int arcane$cacheBits = 12;
    @Unique
    private static final int arcane$cacheSize = 1 << arcane$cacheBits;
    @Unique
    private static final int arcane$cacheMask = arcane$cacheSize - 1;

    @Unique
    private final ThreadLocal<ArcaneVirtualBiomeCache> arcane$cache =
            new ThreadLocal<ArcaneVirtualBiomeCache>() {
                @Override
                protected ArcaneVirtualBiomeCache initialValue() {
                    return new ArcaneVirtualBiomeCache();
                }
            };

    @Inject(
            method = "biomeAt(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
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
        if (!arcane$validY(blockY)) {
            return;
        }
        ArcaneVirtualBiomeCache cache = arcane$cache.get();
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        if (cache.keys[slot] == key) {
            Object value = cache.values[slot];
            if (value != null) {
                cir.setReturnValue(value);
            }
        }
    }

    @Inject(
            method = "biomeAt(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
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
        if (!arcane$validY(blockY)) {
            return;
        }
        Object value = cir.getReturnValue();
        if (value == null) {
            return;
        }
        ArcaneVirtualBiomeCache cache = arcane$cache.get();
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        cache.values[slot] = value;
        cache.keys[slot] = key;
    }

    @Unique
    private static boolean arcane$validY(int blockY) {
        return blockY >= -64 && blockY <= 320;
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
    private static final class ArcaneVirtualBiomeCache {
        private final long[] keys = new long[arcane$cacheSize];
        private final Object[] values = new Object[arcane$cacheSize];
    }
}
