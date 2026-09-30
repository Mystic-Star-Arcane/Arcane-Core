package com.arcanecore.compat.cavesnotcliffs;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.init.Biomes;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;

/** Keeps the dependent 1.12 Mesa Plateau F biome attached to a Badlands/Mesa region. */
public final class MesaPlateauBiomeGuard {
    private static final int[][] NEIGHBORS = {
            {-1, -1}, {0, -1}, {1, -1},
            {-1, 0},             {1, 0},
            {-1, 1},  {0, 1},   {1, 1}
    };
    private static final Biome PLAINS = Biomes.PLAINS;

    private MesaPlateauBiomeGuard() {
    }

    public static boolean isCavesWorld(World world) {
        if (world == null || world.getWorldInfo() == null) {
            return false;
        }
        String typeName = world.getWorldInfo().getTerrainType().getClass().getName();
        return typeName.startsWith("net.celestiald.cavesnotcliffs.world.CavesNotCliffsWorldType");
    }

    /** Filters a biome grid before its biomes are used to build terrain surfaces. */
    public static Biome[] filterGrid(Biome[] biomes, int x, int z, int width, int height,
            BiomeSampler sampler) {
        if (biomes == null || width <= 0 || height <= 0) {
            return biomes;
        }
        int length = Math.min(biomes.length, width * height);
        Biome[] filtered = null;
        for (int index = 0; index < length; ++index) {
            Biome candidate = biomes[index];
            if (!isMesaPlateauF(candidate)
                    || hasBadlandsNeighbor(biomes, width, height, length,
                            x, z, index, sampler)) {
                continue;
            }
            if (filtered == null) {
                filtered = biomes.clone();
            }
            filtered[index] = fallbackBiome(biomes, width, height, length,
                    x, z, index, sampler);
        }
        return filtered == null ? biomes : filtered;
    }

    /**
     * Applies the same one-way rule to a single surface query. The candidate
     * is allowed only when a neighboring sample is already Badlands/Mesa;
     * querying a Plateau F candidate never counts as support.
     */
    public static Biome filterBiome(World world, int x, int z, Biome candidate,
            Biome fallback) {
        if (!isCavesWorld(world) || !isMesaPlateauF(candidate)
                || hasBadlandsNeighbor(world, x, z)) {
            return candidate;
        }
        if (fallback != null && !isMesaPlateauF(fallback)
                && !isBadlandsOrMesa(fallback)) {
            return fallback;
        }
        Biome replacement = fallbackBiome(world, x, z);
        return replacement == null ? PLAINS : replacement;
    }

    /** Repairs stored surface IDs as a final guard for every Caves chunk-generator path. */
    public static void filterChunk(Chunk chunk) {
        if (chunk == null || !isCavesWorld(chunk.getWorld())) {
            return;
        }
        Biome[] surface = new Biome[256];
        for (int z = 0; z < 16; ++z) {
            for (int x = 0; x < 16; ++x) {
                Biome biome = ReidBiomeCompat.biomeAt(chunk, x, z);
                if (biome == null) {
                    return;
                }
                surface[z * 16 + x] = biome;
            }
        }

        World world = chunk.getWorld();
        Biome[] filtered = filterGrid(surface, chunk.x << 4, chunk.z << 4,
                16, 16, (x, z) -> biomeAtWithoutLoading(world, x, z));
        if (filtered == surface) {
            return;
        }

        int[] ids = new int[filtered.length];
        for (int index = 0; index < filtered.length; ++index) {
            ids[index] = Biome.getIdForBiome(filtered[index]);
        }
        if (!ReidBiomeCompat.replaceBiomeIds(chunk, ids)) {
            byte[] legacyIds = chunk.getBiomeArray();
            if (legacyIds == null || legacyIds.length < ids.length) {
                return;
            }
            for (int index = 0; index < ids.length; ++index) {
                if (ids[index] < 0 || ids[index] > 255) {
                    return;
                }
            }
            for (int index = 0; index < ids.length; ++index) {
                legacyIds[index] = (byte) ids[index];
            }
        }
        chunk.markDirty();
    }

    private static boolean hasBadlandsNeighbor(Biome[] biomes, int width, int height,
            int length, int originX, int originZ, int index, BiomeSampler sampler) {
        int localX = index % width;
        int localZ = index / width;
        for (int[] offset : NEIGHBORS) {
            Biome neighbor = gridOrSample(biomes, width, height, length,
                    localX + offset[0], localZ + offset[1],
                    originX + localX + offset[0], originZ + localZ + offset[1], sampler);
            if (isBadlandsOrMesa(neighbor)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasBadlandsNeighbor(World world, int x, int z) {
        if (world == null || world.getBiomeProvider() == null) {
            return false;
        }
        BiomeProvider provider = world.getBiomeProvider();
        for (int[] offset : NEIGHBORS) {
            Biome neighbor = biomeAtWithoutLoading(world,
                    x + offset[0] * 4, z + offset[1] * 4);
            if (isBadlandsOrMesa(neighbor)) {
                return true;
            }
        }
        return false;
    }

    private static Biome fallbackBiome(World world, int x, int z) {
        if (world == null || world.getBiomeProvider() == null) {
            return null;
        }
        BiomeProvider provider = world.getBiomeProvider();
        Biome[] candidates = new Biome[NEIGHBORS.length];
        int[] counts = new int[NEIGHBORS.length];
        int distinct = 0;
        for (int[] offset : NEIGHBORS) {
            Biome neighbor = biomeAtWithoutLoading(world,
                    x + offset[0] * 4, z + offset[1] * 4);
            if (neighbor == null || isMesaPlateauF(neighbor)) {
                continue;
            }
            int candidate = 0;
            while (candidate < distinct && candidates[candidate] != neighbor) {
                ++candidate;
            }
            if (candidate == distinct) {
                candidates[distinct] = neighbor;
                ++distinct;
            }
            ++counts[candidate];
        }
        if (distinct == 0) {
            return null;
        }
        int winner = 0;
        for (int index = 1; index < distinct; ++index) {
            if (counts[index] > counts[winner]) {
                winner = index;
            }
        }
        return candidates[winner];
    }

    private static Biome fallbackBiome(Biome[] biomes, int width, int height, int length,
            int originX, int originZ, int index, BiomeSampler sampler) {
        int localX = index % width;
        int localZ = index / width;
        Biome[] candidates = new Biome[NEIGHBORS.length];
        int[] counts = new int[NEIGHBORS.length];
        int distinct = 0;
        for (int[] offset : NEIGHBORS) {
            Biome neighbor = gridOrSample(biomes, width, height, length,
                    localX + offset[0], localZ + offset[1],
                    originX + localX + offset[0], originZ + localZ + offset[1], sampler);
            if (neighbor == null || isMesaPlateauF(neighbor)) {
                continue;
            }
            int candidate = 0;
            while (candidate < distinct && candidates[candidate] != neighbor) {
                ++candidate;
            }
            if (candidate == distinct) {
                candidates[distinct] = neighbor;
                ++distinct;
            }
            ++counts[candidate];
        }
        if (distinct > 0) {
            int winner = 0;
            for (int indexOfCandidate = 1; indexOfCandidate < distinct;
                    ++indexOfCandidate) {
                if (counts[indexOfCandidate] > counts[winner]) {
                    winner = indexOfCandidate;
                }
            }
            return candidates[winner];
        }

        Biome sampled = sampler == null ? null
                : sampler.biomeAt(originX + localX, originZ + localZ);
        if (sampled != null && !isMesaPlateauF(sampled)
                && !isBadlandsOrMesa(sampled)) {
            return sampled;
        }
        return PLAINS;
    }

    private static Biome gridOrSample(Biome[] biomes, int width, int height, int length,
            int localX, int localZ, int worldX, int worldZ, BiomeSampler sampler) {
        if (localX >= 0 && localX < width && localZ >= 0 && localZ < height) {
            int index = localZ * width + localX;
            if (index < length) {
                return biomes[index];
            }
        }
        return sampler == null ? null : sampler.biomeAt(worldX, worldZ);
    }

    private static Biome biomeAtWithoutLoading(World world, int x, int z) {
        if (world == null || world.getChunkProvider() == null) {
            return null;
        }
        Chunk chunk = world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
        if (chunk != null) {
            Biome stored = ReidBiomeCompat.biomeAt(chunk, x & 15, z & 15);
            if (stored != null) {
                return stored;
            }
        }
        BiomeProvider provider = world.getBiomeProvider();
        return provider == null ? null
                : provider.getBiome(new BlockPos(x, 64, z));
    }

    private static boolean isMesaPlateauF(Biome biome) {
        ResourceLocation id = biome == null ? null : biome.getRegistryName();
        return id != null && "minecraft".equals(id.getResourceDomain())
                && "mesa_clear_rock".equals(id.getResourcePath());
    }

    private static boolean isBadlandsOrMesa(Biome biome) {
        ResourceLocation id = biome == null ? null : biome.getRegistryName();
        if (id == null) {
            return false;
        }
        String domain = id.getResourceDomain();
        String path = id.getResourcePath();
        if ("minecraft".equals(domain)) {
            return "mesa".equals(path) || "mesa_rock".equals(path)
                    || "mutated_mesa".equals(path)
                    || "mutated_mesa_rock".equals(path)
                    || "badlands".equals(path) || "wooded_badlands".equals(path)
                    || "eroded_badlands".equals(path)
                    || "modified_wooded_badlands_plateau".equals(path);
        }
        return path.contains("badlands") || path.equals("mesa")
                || path.equals("mesa_rock");
    }

    public interface BiomeSampler {
        Biome biomeAt(int x, int z);
    }
}
