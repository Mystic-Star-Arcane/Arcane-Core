package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Avoids repeating Caves-Not-Cliffs' terrain-column walk during population.
 * The generator asks both query methods for identical coordinates while it
 * projects and decorates a chunk.  They have separate caches because a
 * decoration biome is not interchangeable with a virtual biome.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsBiomeQueryCacheMixin {
    @Unique
    private final ThreadLocal<ArcaneBiomeQueryCache> arcane$virtualCache =
            new ThreadLocal<ArcaneBiomeQueryCache>() {
                @Override
                protected ArcaneBiomeQueryCache initialValue() {
                    return new ArcaneBiomeQueryCache();
                }
            };

    @Unique
    private final ThreadLocal<ArcaneBiomeQueryCache> arcane$decorationCache =
            new ThreadLocal<ArcaneBiomeQueryCache>() {
                @Override
                protected ArcaneBiomeQueryCache initialValue() {
                    return new ArcaneBiomeQueryCache();
                }
            };

    @Inject(method = "getVirtualBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void arcane$readVirtualBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        arcane$read(arcane$virtualCache.get(), blockX, blockY, blockZ, cir);
    }

    @Inject(method = "getVirtualBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("RETURN"), remap = false, require = 0)
    private void arcane$writeVirtualBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        arcane$write(arcane$virtualCache.get(), blockX, blockY, blockZ,
                cir.getReturnValue());
    }

    @Inject(method = "getDecorationBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void arcane$readDecorationBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        arcane$read(arcane$decorationCache.get(), blockX, blockY, blockZ, cir);
    }

    @Inject(method = "getDecorationBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("RETURN"), remap = false, require = 0)
    private void arcane$writeDecorationBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        arcane$write(arcane$decorationCache.get(), blockX, blockY, blockZ,
                cir.getReturnValue());
    }

    @Unique
    private static void arcane$read(ArcaneBiomeQueryCache cache, int blockX,
            int blockY, int blockZ, CallbackInfoReturnable<Object> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (!arcane$validY(blockY)) {
            return;
        }
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        if (cache.keys[slot] == key) {
            Object value = cache.values[slot];
            if (value != null) {
                cir.setReturnValue(value);
            }
        }
    }

    @Unique
    private static void arcane$write(ArcaneBiomeQueryCache cache, int blockX,
            int blockY, int blockZ, Object value) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (value == null || !arcane$validY(blockY)) {
            return;
        }
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        cache.values[slot] = value;
        cache.keys[slot] = key;
    }

    @Unique
    private static boolean arcane$validY(int blockY) {
        return blockY >= -64 && blockY <= 319;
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
        return ((int) hash) & 4095;
    }

    @Unique
    private static final class ArcaneBiomeQueryCache {
        private final long[] keys = new long[4096];
        private final Object[] values = new Object[4096];
    }
}
