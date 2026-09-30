package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Locale;

/**
 * Repairs Caves-Not-Cliffs' final two-dimensional surface biome projection.
 * The original array is retained and invalid overlay cells are restored after
 * Caves applies its overlay. This keeps underground biomes vertical and keeps
 * Cherry Grove/Magical Forest on land instead of painting oceans.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkSlicer",
        remap = false, priority = 2000)
public abstract class CavesNotCliffsSurfaceBiomeArrayMixin {
    @Unique
    private int[] arcaneCore$baseBiomeIds;
    @Unique private int arcaneCore$chunkX;
    @Unique private int arcaneCore$chunkZ;
    @Unique private static volatile Field arcaneCore$worldField;
    @Unique private static volatile Class<?> arcaneCore$worldOwner;

    @Unique
    private static volatile Field arcaneCore$chunkField;

    @Unique
    private static volatile Class<?> arcaneCore$chunkOwner;

    @Inject(
            method = "applyModdedBiomeOverlay",
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private void arcaneCore$captureBase(int[] biomeIds, int chunkX, int chunkZ,
            CallbackInfo ci) {
        this.arcaneCore$baseBiomeIds = biomeIds == null ? null : biomeIds.clone();
        this.arcaneCore$chunkX = chunkX;
        this.arcaneCore$chunkZ = chunkZ;
    }

    @Inject(
            method = "applyModdedBiomeOverlay",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void arcaneCore$filterFinalSurface(int[] biomeIds, int chunkX, int chunkZ,
            CallbackInfo ci) {
        int[] base = this.arcaneCore$baseBiomeIds;
        if (base == null || biomeIds == null) {
            return;
        }
        Chunk chunk = arcaneCore$findChunk();
        World surfaceWorld = arcaneCore$findWorld();
        int length = Math.min(base.length, biomeIds.length);
        for (int index = 0; index < length; ++index) {
            Biome candidate = arcaneCore$biome(biomeIds[index]);
            Biome original = arcaneCore$biome(base[index]);
            if (arcaneCore$isCaveBiome(candidate)
                    || arcaneCore$isCaveBiome(original)) {
                int blockX = (chunkX << 4) + (index & 15);
                int blockZ = (chunkZ << 4) + ((index >> 4) & 15);
                Biome canonical = CaveBiomesSurfaceBiomeCompat
                        .getCanonicalSurfaceBiome(surfaceWorld, blockX, blockZ);
                if (canonical != null) {
                    biomeIds[index] = Biome.getIdForBiome(canonical);
                    continue;
                }
                if (arcaneCore$isCaveBiome(candidate)
                        && original != null && !arcaneCore$isCaveBiome(original)) {
                    // During initial generation the Chunk is not registered
                    // yet; the captured native surface cell is the safe fallback.
                    biomeIds[index] = base[index];
                    continue;
                }
            }
            Biome projected = CavesNotCliffsNativeProjectionCompat
                    .projectSurfaceBiome(original);
            if (projected != null) {
                biomeIds[index] = Biome.getIdForBiome(projected);
                continue;
            }
            if (arcaneCore$mustRestore(candidate, original, chunk, index)) {
                biomeIds[index] = base[index];
            }
        }
        // The caller owns the final write through ExtendedBiomeStorageCompat.
        // Do not write REID here: this callback runs before that storage write
        // and a reflective early write can race the chunk serializer, leaving
        // a mixture of old and new biome cells in the same chunk.
        this.arcaneCore$baseBiomeIds = null;
    }

    @Unique
    private static boolean arcaneCore$mustRestore(Biome candidate, Biome original,
            Chunk chunk, int index) {
        if (candidate == null) {
            return false;
        }
        if (arcaneCore$isCaveBiome(candidate)) {
            return true;
        }
        if (!arcaneCore$isExternal(candidate)) {
            return false;
        }
        if (arcaneCore$isCherry(candidate)
                && !arcaneCore$isCherryProjectionBase(original)) {
            return true;
        }
        if (arcaneCore$isMagicalForest(candidate)
                && !arcaneCore$isMagicalForestProjectionBase(original)) {
            return true;
        }
        if (original == null || arcaneCore$isWaterBiome(original)
                || arcaneCore$isCaveBiome(original)) {
            return true;
        }
        return false;
    }

    @Unique
    private static int arcaneCore$surfaceY(Chunk chunk, int x, int z) {
        return chunk == null ? Integer.MIN_VALUE : chunk.getHeightValue(x, z);
    }

    @Unique
    private static Biome arcaneCore$biome(int id) {
        return ReidBiomeCompat.biomeFromId(id);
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
    private static boolean arcaneCore$isCherryProjectionBase(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.equals("cavesnotcliffs:meadow")
                || id.equals("cavebiomes:meadow");
    }

    @Unique
    private static boolean arcaneCore$isMagicalForestProjectionBase(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.endsWith(":magical_forest") || id.endsWith(":forest");
    }

    @Unique
    private static boolean arcaneCore$isCaveBiome(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.endsWith(":lush_caves") || id.endsWith(":dripstone_caves")
                || id.endsWith(":lushcaves") || id.endsWith(":dripstonecaves");
    }

    @Unique
    private static boolean arcaneCore$isWaterBiome(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.contains("ocean") || id.contains("river") || id.contains("sea")
                || id.endsWith(":beach") || id.endsWith(":shore");
    }

    @Unique
    private static Biome arcaneCore$surfaceBiome(World world, int chunkX,
            int chunkZ, int index) {
        if (world == null || world.getBiomeProvider() == null) {
            return null;
        }
        int localX = index & 15;
        int localZ = (index >> 4) & 15;
        try {
            Biome biome = world.getBiomeProvider().getBiome(new BlockPos(
                    (chunkX << 4) + localX,
                    CaveBiomesSurfaceBiomeCompat.SURFACE_SAMPLE_Y,
                    (chunkZ << 4) + localZ));
            return biome != null && !arcaneCore$isCaveBiome(biome)
                    ? biome : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Unique
    private static boolean arcaneCore$isHighland(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.contains("mountain") || id.contains("meadow")
                || id.contains("grove") || id.contains("peak")
                || id.contains("windswept") || id.contains("alpine")
                || id.contains("slope") || id.contains("highland")
                || id.contains("hill") || id.contains("stony");
    }

    @Unique
    private static String arcaneCore$id(Biome biome) {
        if (biome == null) {
            return "";
        }
        ResourceLocation name = biome.getRegistryName();
        if (name != null) {
            return name.toString().toLowerCase(Locale.ROOT);
        }
        String text = biome.getBiomeName();
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }

    @Unique
    private Chunk arcaneCore$findChunk() {
        Class<?> owner = getClass();
        Field field = arcaneCore$chunkField;
        if (field == null || arcaneCore$chunkOwner != owner) {
            synchronized (CavesNotCliffsSurfaceBiomeArrayMixin.class) {
                field = arcaneCore$chunkField;
                if (field == null || arcaneCore$chunkOwner != owner) {
                    field = null;
                    for (Class<?> type = owner; type != null && field == null;
                            type = type.getSuperclass()) {
                        for (Field candidate : type.getDeclaredFields()) {
                            if (Chunk.class.isAssignableFrom(candidate.getType())) {
                                field = candidate;
                                break;
                            }
                        }
                    }
                    if (field != null) {
                        field.setAccessible(true);
                    }
                    arcaneCore$chunkField = field;
                    arcaneCore$chunkOwner = owner;
                }
            }
        }
        try {
            if (field != null) {
                return (Chunk) field.get(this);
            }
            World world = arcaneCore$findWorld();
            return world == null ? null : world.getChunkFromChunkCoords(
                    this.arcaneCore$chunkX, this.arcaneCore$chunkZ);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Unique
    private World arcaneCore$findWorld() {
        Class<?> owner = getClass();
        Field field = arcaneCore$worldField;
        if (field == null || arcaneCore$worldOwner != owner) {
            synchronized (CavesNotCliffsSurfaceBiomeArrayMixin.class) {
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
        try {
            return field == null ? null : (World) field.get(this);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
