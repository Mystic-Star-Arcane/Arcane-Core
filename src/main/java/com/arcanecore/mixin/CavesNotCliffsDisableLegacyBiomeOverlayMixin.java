package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the native Caves-Not-Cliffs climate biome as the surface biome.
 *
 * <p>V118ChunkSlicer first computes the 1.18 biome for every surface cell,
 * then applies ModdedBiomeOverlay's old two-dimensional 1.12 biome layer over
 * the same cells.  That second pass is independent of the native climate
 * sample and is what can put taiga, ocean, or snowy plains in a completely
 * unrelated native terrain cell.  The native V118BiomeMapper already maps
 * every native biome to its registered 1.12 projection, so the legacy overlay
 * must not overwrite that result.</p>
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkSlicer",
        remap = false, priority = 2500)
public abstract class CavesNotCliffsDisableLegacyBiomeOverlayMixin {
    @Inject(
            method = "applyModdedBiomeOverlay([III)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$keepNativeProjection(int[] biomeIds,
            int chunkX, int chunkZ, CallbackInfo ci) {
        ci.cancel();
    }

    /**
     * The HEAD cancellation above protects direct calls. This redirect also
     * protects the actual generation seam, so an older transformed copy of
     * the overlay cannot repaint the native surface array before storage.
     */
    @Redirect(
            method = "projectSurfaceBiomes(Lnet/celestiald/cavesnotcliffs/worldgen/v118/TerrainColumn;"
                    + "Lnet/minecraft/world/chunk/Chunk;)V",
            at = @At(value = "INVOKE", target =
                    "Lnet/celestiald/cavesnotcliffs/world/V118ChunkSlicer;"
                            + "applyModdedBiomeOverlay([III)V"),
            remap = false,
            require = 0
    )
    private void arcaneCore$skipLegacyOverlay(@Coerce Object slicer,
            int[] biomeIds, int chunkX, int chunkZ) {
        // Native TerrainColumn.surfaceBiomeId is the sole surface authority.
    }
}
