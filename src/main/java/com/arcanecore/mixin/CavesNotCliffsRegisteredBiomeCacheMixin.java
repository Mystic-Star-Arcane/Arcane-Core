package com.arcanecore.mixin;

import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Avoids repeating the native virtual-biome sample and registered-biome
 * mapping for the same block coordinate. CaveBiomesAPI and legacy render
 * paths frequently query identical coordinates several times while a chunk
 * is being drawn. The cache is thread-local because client and worldgen
 * queries may occur on different threads.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsRegisteredBiomeCacheMixin {
    @Unique
    private static final int arcane$cacheBits = 14;
    @Unique
    private static final int arcane$cacheSize = 1 << arcane$cacheBits;
    @Unique
    private static final int arcane$cacheMask = arcane$cacheSize - 1;

    @Unique
    private final ThreadLocal<ArcaneRegisteredBiomeCache> arcane$registeredBiomeCache =
            new ThreadLocal<ArcaneRegisteredBiomeCache>() {
                @Override
                protected ArcaneRegisteredBiomeCache initialValue() {
                    return new ArcaneRegisteredBiomeCache();
                }
            };

    @Inject(
            method = "getRegisteredVirtualBiome(III)Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane$readRegisteredBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (blockY < -64 || blockY > 319) {
            return;
        }
        ArcaneRegisteredBiomeCache cache = arcane$registeredBiomeCache.get();
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        if (cache.keys[slot] == key) {
            Biome value = cache.values[slot];
            if (value != null) {
                cir.setReturnValue(value);
            }
        }
    }

    @Inject(
            method = "getRegisteredVirtualBiome(III)Lnet/minecraft/world/biome/Biome;",
            at = @At("RETURN"),
            remap = false,
            require = 0
    )
    private void arcane$writeRegisteredBiome(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (blockY < -64 || blockY > 319) {
            return;
        }
        Biome value = cir.getReturnValue();
        if (value == null) {
            return;
        }
        ArcaneRegisteredBiomeCache cache = arcane$registeredBiomeCache.get();
        long key = arcane$pack(blockX, blockY, blockZ);
        int slot = arcane$slot(key);
        // Publish the value before the key so a concurrent read can only miss,
        // never observe a new key paired with an old value.
        cache.values[slot] = value;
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
    private static final class ArcaneRegisteredBiomeCache {
        private final long[] keys = new long[arcane$cacheSize];
        private final Biome[] values = new Biome[arcane$cacheSize];
    }
}
