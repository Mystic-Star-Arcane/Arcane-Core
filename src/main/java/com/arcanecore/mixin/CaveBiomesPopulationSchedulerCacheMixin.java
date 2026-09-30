package com.arcanecore.mixin;

import net.celestiald.cavebiomes.api.IExtendedPopulationGenerator;
import net.celestiald.cavebiomes.world.population.ExtendedChunkPopulationAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/**
 * Replaces CaveBiomesAPI's loaded-region population scheduler.
 *
 * The original implementation can prepare detached chunks with provideChunk()
 * while already inside provideChunk(), then repeats a complete neighborhood
 * scan for every candidate. The profile showed this recursive path consuming
 * most of the server thread. This implementation preserves the loaded-only
 * readiness rule, snapshots the required area once, and uses a summed-area
 * table for every candidate check. Missing neighbors are left to the normal
 * chunk-loading queue; population runs when the complete region is loaded.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavebiomes.world.population.PopulationRegionScheduler",
        remap = false, priority = 2000)
public abstract class CaveBiomesPopulationSchedulerCacheMixin {
    @Unique
    private static final ThreadLocal<ArcanePopulationScratch> arcaneCore$scratch =
            new ThreadLocal<ArcanePopulationScratch>() {
                @Override
                protected ArcanePopulationScratch initialValue() {
                    return new ArcanePopulationScratch();
                }
            };

    @Unique
    private static final ThreadLocal<java.util.Set<Chunk>> arcaneCore$inProgress =
            new ThreadLocal<java.util.Set<Chunk>>() {
                @Override
                protected java.util.Set<Chunk> initialValue() {
                    return java.util.Collections.newSetFromMap(
                            new java.util.IdentityHashMap<Chunk, Boolean>());
                }
            };

    /**
     * Replaces the provider-based population entry point without recursively
     * generating missing neighbors.
     *
     * @author Arcane Core
     * @reason Prevent recursive provider generation and repeated readiness scans.
     */
    @Overwrite(remap = false)
    public static boolean populateLoadedRegions(IChunkProvider provider,
            IChunkGenerator generator, int loadedChunkX, int loadedChunkZ) {
        if (!(generator instanceof IExtendedPopulationGenerator)) {
            return false;
        }
        int radius = ((IExtendedPopulationGenerator) generator).getPopulationRadius();
        if (radius < 1 || radius > 8) {
            throw new IllegalArgumentException(
                    "Population radius must be in [1, 8]: " + radius);
        }

        int scanRadius = radius * 2;
        int side = scanRadius * 2 + 1;
        int stride = side + 1;
        int required = (radius * 2 + 1) * (radius * 2 + 1);
        ArcanePopulationScratch scratch = arcaneCore$scratch.get();
        scratch.ensure(side, stride);
        java.util.Arrays.fill(scratch.prefix, 0);

        // Snapshot each provider cell once. The original scheduler repeats
        // these lookups for every candidate readiness square.
        for (int row = 0; row < side; ++row) {
            int prefixRow = (row + 1) * stride;
            int previousRow = row * stride;
            int relativeZ = row - scanRadius;
            scratch.prefix[prefixRow] = 0;
            for (int col = 0; col < side; ++col) {
                int relativeX = col - scanRadius;
                Chunk chunk = provider.getLoadedChunk(
                        loadedChunkX + relativeX, loadedChunkZ + relativeZ);
                boolean loaded = chunk != null && chunk.isLoaded();
                scratch.chunks[row * side + col] = loaded ? chunk : null;
                scratch.prefix[prefixRow + col + 1] = (loaded ? 1 : 0)
                        + scratch.prefix[previousRow + col + 1]
                        + scratch.prefix[prefixRow + col]
                        - scratch.prefix[previousRow + col];
            }
        }

        // Preserve the original candidateX-then-candidateZ order, but commit
        // at most one complete population pass per Chunk.populate invocation.
        // V118ChunkGenerator.populate runs the entire feature pipeline; doing
        // all ready candidates here makes one server tick pay for a whole
        // neighborhood and was the dominant source of the observed TPS drop.
        for (int candidateX = -radius; candidateX <= radius; ++candidateX) {
            for (int candidateZ = -radius; candidateZ <= radius; ++candidateZ) {
                int candidateIndex = (candidateZ + scanRadius) * side
                        + candidateX + scanRadius;
                Chunk candidate = scratch.chunks[candidateIndex];
                if (candidate == null || candidate.isTerrainPopulated()) {
                    continue;
                }
                java.util.Set<Chunk> inProgress = arcaneCore$inProgress.get();
                if (inProgress.contains(candidate)) {
                    continue;
                }
                int minCol = candidateX - radius + scanRadius;
                int maxCol = candidateX + radius + scanRadius;
                int minRow = candidateZ - radius + scanRadius;
                int maxRow = candidateZ + radius + scanRadius;
                if (arcaneCore$rectangle(scratch.prefix, stride,
                        minCol, minRow, maxCol, maxRow) == required) {
                    if (inProgress.add(candidate)) {
                        try {
                            // The protected Chunk population entry point runs
                            // checkLight, the native Caves population pass, and
                            // Forge GameRegistry world generators in order.
                            ((ExtendedChunkPopulationAccess) (Object) candidate)
                                    .cavebiomes$populate(generator);
                            // Neighboring Chunk.populate calls will drain the
                            // remaining ready candidates on later ticks.
                            return true;
                        } finally {
                            inProgress.remove(candidate);
                        }
                    }
                }
            }
        }
        return true;
    }

    @Unique
    private static int arcaneCore$rectangle(int[] prefix, int stride,
            int minCol, int minRow, int maxCol, int maxRow) {
        int right = maxCol + 1;
        int bottom = maxRow + 1;
        return prefix[bottom * stride + right]
                - prefix[minRow * stride + right]
                - prefix[bottom * stride + minCol]
                + prefix[minRow * stride + minCol];
    }

    @Unique
    private static final class ArcanePopulationScratch {
        private int side;
        private int stride;
        private int[] prefix = new int[0];
        private Chunk[] chunks = new Chunk[0];

        private void ensure(int requestedSide, int requestedStride) {
            if (requestedSide == side && requestedStride == stride) {
                return;
            }
            side = requestedSide;
            stride = requestedStride;
            prefix = new int[(side + 1) * stride];
            chunks = new Chunk[side * side];
        }
    }
}
