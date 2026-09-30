package com.arcanecore.mixin;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Prevents invalid external-biome decoration on ocean/low Cherry columns. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 2000)
public abstract class CavesNotCliffsExternalDecorationGuardMixin {
    @Unique
    private static volatile Field arcaneCore$worldField;
    @Unique
    private static volatile Class<?> arcaneCore$worldOwner;
    @Unique
    private static volatile Field arcaneCore$overlayField;
    @Unique
    private static volatile Class<?> arcaneCore$overlayOwner;

    @Inject(
            method = "decorateModdedBiome",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$skipInvalidDecoration(int chunkX, int chunkZ,
            CallbackInfo ci) {
        World world = arcaneCore$world();
        Biome biome = arcaneCore$overlayBiome(chunkX * 16 + 8, chunkZ * 16 + 8);
        if (world == null || biome == null || !arcaneCore$isExternal(biome)) {
            return;
        }
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        int y = chunk.getHeightValue(8, 8);
        if (arcaneCore$isCherry(biome) && y < 96) {
            ci.cancel();
            return;
        }
        if (arcaneCore$isMagicalForest(biome) && y > 0
                && world.getBlockState(new BlockPos(chunkX * 16 + 8, y - 1,
                chunkZ * 16 + 8)).getMaterial().isLiquid()) {
            ci.cancel();
        }
    }

    @Unique
    private Biome arcaneCore$overlayBiome(int x, int z) {
        Field field = arcaneCore$findOverlayField();
        if (field == null) {
            return null;
        }
        try {
            Object overlay = field.get(this);
            if (overlay == null) {
                return null;
            }
            Method method = overlay.getClass().getDeclaredMethod("moddedBiomeAt",
                    int.class, int.class);
            method.setAccessible(true);
            Object value = method.invoke(overlay, x, z);
            return value instanceof Biome ? (Biome) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Unique
    private World arcaneCore$world() {
        Field field = arcaneCore$findWorldField();
        try {
            Object value = field == null ? null : field.get(this);
            return value instanceof World ? (World) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Unique
    private Field arcaneCore$findWorldField() {
        Class<?> owner = getClass();
        Field field = arcaneCore$worldField;
        if (field == null || arcaneCore$worldOwner != owner) {
            synchronized (CavesNotCliffsExternalDecorationGuardMixin.class) {
                field = arcaneCore$worldField;
                if (field == null || arcaneCore$worldOwner != owner) {
                    field = null;
                    for (Class<?> type = owner; type != null && field == null;
                            type = type.getSuperclass()) {
                        for (Field candidate : type.getDeclaredFields()) {
                            if (World.class.isAssignableFrom(candidate.getType())) {
                                field = candidate;
                                break;
                            }
                        }
                    }
                    if (field != null) {
                        field.setAccessible(true);
                    }
                    arcaneCore$worldField = field;
                    arcaneCore$worldOwner = owner;
                }
            }
        }
        return field;
    }

    @Unique
    private Field arcaneCore$findOverlayField() {
        Class<?> owner = getClass();
        Field field = arcaneCore$overlayField;
        if (field == null || arcaneCore$overlayOwner != owner) {
            synchronized (CavesNotCliffsExternalDecorationGuardMixin.class) {
                field = arcaneCore$overlayField;
                if (field == null || arcaneCore$overlayOwner != owner) {
                    field = null;
                    for (Class<?> type = owner; type != null && field == null;
                            type = type.getSuperclass()) {
                        for (Field candidate : type.getDeclaredFields()) {
                            if (candidate.getType().getName().endsWith("ModdedBiomeOverlay")) {
                                field = candidate;
                                break;
                            }
                        }
                    }
                    if (field != null) {
                        field.setAccessible(true);
                    }
                    arcaneCore$overlayField = field;
                    arcaneCore$overlayOwner = owner;
                }
            }
        }
        return field;
    }

    @Unique
    private static boolean arcaneCore$isExternal(Biome biome) {
        return arcaneCore$isCherry(biome) || arcaneCore$isMagicalForest(biome);
    }

    @Unique
    private static boolean arcaneCore$isCherry(Biome biome) {
        return arcaneCore$id(biome).contains("cherry");
    }

    @Unique
    private static boolean arcaneCore$isMagicalForest(Biome biome) {
        return arcaneCore$id(biome).endsWith(":magical_forest");
    }

    @Unique
    private static String arcaneCore$id(Biome biome) {
        return biome == null || biome.getRegistryName() == null
                ? "" : biome.getRegistryName().toString().toLowerCase(java.util.Locale.ROOT);
    }
}
