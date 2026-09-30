package com.arcanecore.mixin;

import java.lang.ref.WeakReference;

import net.celestiald.cavebiomes.api.BiomeLayerAPI;
import net.celestiald.cavebiomes.api.IWorldVerticalBiomeProvider;
import net.celestiald.cavebiomes.api.IVerticalBiomeProvider;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches CaveBiomesAPI's provider-chain result for repeated coordinate
 * queries. Rendering and legacy block checks commonly ask for the same
 * block-space biome several times in one thread. The cache is thread-local,
 * direct-mapped, and small enough to be discarded naturally with the calling
 * thread; world identity and the incoming base biome are part of the key so
 * different dimensions/providers cannot share a result.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavebiomes.api.BiomeLayerAPI",
        remap = false, priority = 1100)
public abstract class CaveBiomesBiomeLayerResolveCacheMixin {
    @Unique
    private static final int arcane$cacheBits = 11;
    @Unique
    private static final int arcane$cacheSize = 1 << arcane$cacheBits;
    @Unique
    private static final int arcane$cacheMask = arcane$cacheSize - 1;

    @Unique
    private static volatile long arcane$providerGeneration;

    @Unique
    private static final int arcane$worldGuardBits = 6;
    @Unique
    private static final int arcane$worldGuardSize = 1 << arcane$worldGuardBits;
    @Unique
    private static final int arcane$worldGuardMask = arcane$worldGuardSize - 1;

    @Unique
    private static final ThreadLocal<ArcaneWorldProviderGuard> arcane$worldProviderGuard =
            new ThreadLocal<ArcaneWorldProviderGuard>() {
                @Override
                protected ArcaneWorldProviderGuard initialValue() {
                    return new ArcaneWorldProviderGuard();
                }
            };

    @Unique
    private static final ThreadLocal<ArcaneLayerCache> arcane$cache =
            new ThreadLocal<ArcaneLayerCache>() {
                @Override
                protected ArcaneLayerCache initialValue() {
                    return new ArcaneLayerCache();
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
    private static void arcane$readStatic(int x, int y, int z, Biome base,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (y < -64 || y > 319) {
            return;
        }
        if (!BiomeLayerAPI.hasProviders()) {
            cir.setReturnValue(base);
            return;
        }
        ArcaneLayerCache cache = arcane$cache.get();
        long key = arcane$pack(x, y, z);
        int slot = arcane$slot(key);
        long generation = arcane$providerGeneration;
        if (cache.staticGenerations[slot] == generation
                && cache.staticKeys[slot] == key && cache.staticBases[slot] == base) {
            Biome value = cache.staticValues[slot];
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
    private static void arcane$writeStatic(int x, int y, int z, Biome base,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (y < -64 || y > 319) {
            return;
        }
        if (!BiomeLayerAPI.hasProviders()) {
            cir.setReturnValue(base);
            return;
        }
        Biome value = cir.getReturnValue();
        if (value == null) {
            return;
        }
        ArcaneLayerCache cache = arcane$cache.get();
        long key = arcane$pack(x, y, z);
        int slot = arcane$slot(key);
        long generation = arcane$providerGeneration;
        cache.staticValues[slot] = value;
        cache.staticBases[slot] = base;
        cache.staticKeys[slot] = key;
        cache.staticGenerations[slot] = generation;
    }

    @Inject(
            method = "resolve(Lnet/minecraft/world/World;IIILnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private static void arcane$readWorld(World world, int x, int y, int z, Biome base,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (world == null || y < -64 || y > 319) {
            return;
        }
        if (!BiomeLayerAPI.hasProviders()) {
            return;
        }
        ArcaneLayerCache cache = arcane$cache.get();
        long key = arcane$pack(x, y, z);
        int slot = arcane$slot(key);
        long generation = arcane$providerGeneration;
        WeakReference<World> worldReference = cache.worlds[slot];
        if (cache.worldGenerations[slot] == generation
                && cache.worldKeys[slot] == key
                && worldReference != null && worldReference.get() == world
                && cache.worldBases[slot] == base) {
            Biome value = cache.worldValues[slot];
            if (value != null) {
                cir.setReturnValue(value);
            }
        }
    }

    @Inject(
            method = "resolve(Lnet/minecraft/world/World;IIILnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("RETURN"),
            remap = false,
            require = 0
    )
    private static void arcane$writeWorld(World world, int x, int y, int z, Biome base,
            CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (world == null || y < -64 || y > 319) {
            return;
        }
        if (!BiomeLayerAPI.hasProviders()) {
            return;
        }
        Biome value = cir.getReturnValue();
        if (value == null) {
            return;
        }
        ArcaneLayerCache cache = arcane$cache.get();
        long key = arcane$pack(x, y, z);
        int slot = arcane$slot(key);
        long generation = arcane$providerGeneration;
        cache.worldValues[slot] = value;
        cache.worldBases[slot] = base;
        cache.worlds[slot] = new WeakReference<World>(world);
        cache.worldKeys[slot] = key;
        cache.worldGenerations[slot] = generation;
    }

    @Inject(
            method = "hasProviders(Lnet/minecraft/world/World;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private static void arcane$readWorldProviderGuard(World world,
            CallbackInfoReturnable<Boolean> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (world == null) {
            return;
        }
        if (!BiomeLayerAPI.hasProviders()) {
            cir.setReturnValue(false);
            return;
        }
        ArcaneWorldProviderGuard cache = arcane$worldProviderGuard.get();
        int slot = arcane$worldProviderSlot(world);
        WeakReference<World> worldReference = cache.worlds[slot];
        if (cache.generations[slot] == arcane$providerGeneration
                && worldReference != null && worldReference.get() == world) {
            cir.setReturnValue(cache.values[slot]);
        }
    }

    @Inject(
            method = "hasProviders(Lnet/minecraft/world/World;)Z",
            at = @At("RETURN"),
            remap = false,
            require = 0
    )
    private static void arcane$writeWorldProviderGuard(World world,
            CallbackInfoReturnable<Boolean> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (world == null) {
            return;
        }
        ArcaneWorldProviderGuard cache = arcane$worldProviderGuard.get();
        int slot = arcane$worldProviderSlot(world);
        cache.values[slot] = cir.getReturnValue();
        cache.worlds[slot] = new WeakReference<World>(world);
        cache.generations[slot] = arcane$providerGeneration;
    }

    @Inject(
            method = "register(Lnet/celestiald/cavebiomes/api/IVerticalBiomeProvider;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcane$invalidateAfterCoordinateProviderRegistration(
            IVerticalBiomeProvider provider, CallbackInfo ci) {
        arcane$providerGeneration++;
    }

    @Inject(
            method = "register(Lnet/celestiald/cavebiomes/api/IWorldVerticalBiomeProvider;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcane$invalidateAfterWorldProviderRegistration(
            IWorldVerticalBiomeProvider provider, CallbackInfo ci) {
        arcane$providerGeneration++;
    }

    @Inject(
            method = "unregister(Lnet/celestiald/cavebiomes/api/IVerticalBiomeProvider;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcane$invalidateAfterCoordinateProviderUnregistration(
            IVerticalBiomeProvider provider, CallbackInfo ci) {
        arcane$providerGeneration++;
    }

    @Inject(
            method = "unregister(Lnet/celestiald/cavebiomes/api/IWorldVerticalBiomeProvider;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcane$invalidateAfterWorldProviderUnregistration(
            IWorldVerticalBiomeProvider provider, CallbackInfo ci) {
        arcane$providerGeneration++;
    }

    @Inject(
            method = "clear()V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcane$invalidateAfterProviderClear(CallbackInfo ci) {
        arcane$providerGeneration++;
    }

    @Unique
    private static long arcane$pack(int x, int y, int z) {
        return (((long) x & 0x03ffffffL) << 36)
                | (((long) z & 0x03ffffffL) << 10)
                | ((long) (y + 64) & 0x03ffL);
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
    private static int arcane$worldProviderSlot(World world) {
        int hash = System.identityHashCode(world);
        hash ^= hash >>> 16;
        return hash & arcane$worldGuardMask;
    }

    @Unique
    private static final class ArcaneLayerCache {
        private final long[] staticKeys = new long[arcane$cacheSize];
        private final long[] staticGenerations = new long[arcane$cacheSize];
        private final Biome[] staticBases = new Biome[arcane$cacheSize];
        private final Biome[] staticValues = new Biome[arcane$cacheSize];
        private final long[] worldKeys = new long[arcane$cacheSize];
        private final long[] worldGenerations = new long[arcane$cacheSize];
        @SuppressWarnings("unchecked")
        private final WeakReference<World>[] worlds =
                (WeakReference<World>[]) new WeakReference<?>[arcane$cacheSize];
        private final Biome[] worldBases = new Biome[arcane$cacheSize];
        private final Biome[] worldValues = new Biome[arcane$cacheSize];
    }

    @Unique
    private static final class ArcaneWorldProviderGuard {
        private final long[] generations = new long[arcane$worldGuardSize];
        @SuppressWarnings("unchecked")
        private final WeakReference<World>[] worlds =
                (WeakReference<World>[]) new WeakReference<?>[arcane$worldGuardSize];
        private final boolean[] values = new boolean[arcane$worldGuardSize];
    }
}
