package com.arcanecore.mixin;

import net.celestiald.cavebiomes.api.IExtendedPopulationGenerator;
import net.celestiald.cavebiomes.world.population.ExtendedChunkPopulationAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Redirects the exact CaveBiomesAPI handler shown by the profiler:
 * handler$bgj000$cavebiomesap$cavebiomes$populateLoadedRegion.
 *
 * The original scheduler calls provideChunk() while already inside
 * provideChunk(), causing recursive population and the observed TPS collapse.
 * Existing detached chunks are brought through onLoad(), but missing chunks are
 * never generated from this path; they will be handled when they arrive.
 */
@Mixin(value = Chunk.class, priority = 800)
public abstract class CaveBiomesChunkPopulationHandlerMixin {
    @Unique
    private static final ThreadLocal<ArcanePopulationScratch> arcaneCore$scratch =
            new ThreadLocal<ArcanePopulationScratch>() {
                @Override
                protected ArcanePopulationScratch initialValue() {
                    return new ArcanePopulationScratch();
                }
            };

    @Redirect(
            method = "handler$bgj000$cavebiomesap$cavebiomes$populateLoadedRegion",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/celestiald/cavebiomes/world/population/PopulationRegionScheduler;populateLoadedRegions(Lnet/minecraft/world/chunk/IChunkProvider;Lnet/minecraft/world/gen/IChunkGenerator;II)Z"
            ),
            require = 0,
            remap = false
    )
    private static boolean arcaneCore$replacePopulationScheduler(
            IChunkProvider provider, IChunkGenerator generator,
            int loadedChunkX, int loadedChunkZ) {
        if (!(generator instanceof IExtendedPopulationGenerator)) {
            return false;
        }
        int radius = ((IExtendedPopulationGenerator) generator).getPopulationRadius();
        if (radius < 1 || radius > 8) {
            throw new IllegalArgumentException(
                    "Population radius must be in [1, 8]: " + radius);
        }
        arcaneCore$loadExistingDetachedRegion(provider,
                loadedChunkX, loadedChunkZ, radius);

        int scanRadius = radius * 2;
        int side = scanRadius * 2 + 1;
        int stride = side + 1;
        int required = (radius * 2 + 1) * (radius * 2 + 1);
        ArcanePopulationScratch scratch = arcaneCore$scratch.get();
        scratch.ensure(side, stride);
        java.util.Arrays.fill(scratch.prefix, 0);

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

        for (int candidateX = -radius; candidateX <= radius; ++candidateX) {
            for (int candidateZ = -radius; candidateZ <= radius; ++candidateZ) {
                int candidateIndex = (candidateZ + scanRadius) * side
                        + candidateX + scanRadius;
                Chunk candidate = scratch.chunks[candidateIndex];
                if (candidate == null || candidate.isTerrainPopulated()) {
                    continue;
                }
                int minCol = candidateX - radius + scanRadius;
                int maxCol = candidateX + radius + scanRadius;
                int minRow = candidateZ - radius + scanRadius;
                int maxRow = candidateZ + radius + scanRadius;
                if (arcaneCore$rectangle(scratch.prefix, stride,
                        minCol, minRow, maxCol, maxRow) == required) {
                    ((ExtendedChunkPopulationAccess) (Object) candidate)
                            .cavebiomes$populate(generator);
                }
            }
        }
        return true;
    }

    @Unique
    private static void arcaneCore$loadExistingDetachedRegion(
            IChunkProvider provider, int centerX, int centerZ, int radius) {
        for (int offsetX = -radius; offsetX <= radius; ++offsetX) {
            for (int offsetZ = -radius; offsetZ <= radius; ++offsetZ) {
                Chunk chunk = provider.getLoadedChunk(centerX + offsetX,
                        centerZ + offsetZ);
                if (chunk != null && !chunk.isLoaded()) {
                    chunk.onLoad();
                }
            }
        }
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
