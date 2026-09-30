package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Prevents the 3-D underground climate band from becoming the 2-D surface biome. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.V118TerrainColumnGenerator",
        remap = false, priority = 2100)
public abstract class CavesNotCliffsSurfaceColumnGenerationMixin {
    @Redirect(
            method = "generateUncached(II)Lnet/celestiald/cavesnotcliffs/worldgen/v118/TerrainColumn;",
            at = @At(value = "INVOKE", target =
                    "Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118BiomeManager;getBiome(III)"
                            + "Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
                    ordinal = 0),
            require = 1, remap = false)
    @Coerce
    private Object arcaneCore$correctSurfaceSample(@Coerce Object biomeManager,
            int blockX, int surfaceY, int blockZ) {
        return com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat
                .resolveNativeSurfaceBiome(biomeManager, blockX, surfaceY, blockZ);
    }
}
