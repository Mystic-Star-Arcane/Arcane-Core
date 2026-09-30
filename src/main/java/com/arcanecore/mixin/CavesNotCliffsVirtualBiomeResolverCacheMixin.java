package com.arcanecore.mixin;

import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches the hot virtual-biome resolver path used by CaveBiomesAPI and by
 * repeated world/render biome queries. The resolver is immutable for a world;
 * the base biome identity is part of the key because the method accepts it as
 * a fallback input.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.VirtualBiomeResolverRegistry$Resolver",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsVirtualBiomeResolverCacheMixin {
    private static final int CACHE_BITS = 14;
    private static final int CACHE_SIZE = 1 << CACHE_BITS;
    private static final int CACHE_MASK = CACHE_SIZE - 1;

    @Unique
    private final ThreadLocal<ArcaneResolverCache> arcane$cache =
            new ThreadLocal<ArcaneResolverCache>() {
                @Override
                protected ArcaneResolverCache initialValue() {
                    return new ArcaneResolverCache();
                }
            };

    @Inject(
            method = "resolve(IIILnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane$readCache(int x, int y, int z, Biome base,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (y < -64 || y > 319) {
            return;
        }
        ArcaneResolverCache cache = arcane$cache.get();
        long key = pack(x, y, z);
        int slot = slot(key);
        if (cache.keys[slot] == key && cache.bases[slot] == base) {
            Biome value = cache.values[slot];
            if (value != null) {
                cir.setReturnValue(value);
            }
        }
    }

    @Inject(
            method = "resolve(IIILnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("RETURN"),
            remap = false,
            require = 0
    )
    private void arcane$writeCache(int x, int y, int z, Biome base,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isTerrainWorkerThread()) {
            return;
        }
        if (y < -64 || y > 319) {
            return;
        }
        Biome value = cir.getReturnValue();
        if (value == null) {
            return;
        }
        ArcaneResolverCache cache = arcane$cache.get();
        long key = pack(x, y, z);
        int slot = slot(key);
        cache.values[slot] = value;
        cache.bases[slot] = base;
        cache.keys[slot] = key;
    }

    @Unique
    private static long pack(int x, int y, int z) {
        return (((long) x & 0x03ffffffL) << 36)
                | (((long) z & 0x03ffffffL) << 10)
                | ((long) (y + 64) & 0x03ffL);
    }

    @Unique
    private static int slot(long key) {
        long hash = key * -7046029254386353131L;
        hash ^= hash >>> 33;
        hash *= -49064778989728563L;
        hash ^= hash >>> 29;
        return ((int) hash) & CACHE_MASK;
    }

    @Unique
    private static final class ArcaneResolverCache {
        private final long[] keys = new long[CACHE_SIZE];
        private final Biome[] bases = new Biome[CACHE_SIZE];
        private final Biome[] values = new Biome[CACHE_SIZE];
    }
}
