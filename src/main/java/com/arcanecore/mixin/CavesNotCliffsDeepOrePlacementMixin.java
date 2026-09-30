package com.arcanecore.mixin;

import net.celestiald.cavebiomes.api.WorldHeightAPI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Extends Caves-Not-Cliffs' own 1.18 ore placement sampler to CaveBiomesAPI's
 * actual build-height range. This is the Caves path used for both its native
 * ores and ore features registered through its placement catalog; it does not
 * invoke vanilla BiomeDecorator or Farmers-Future-Delight code.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.V118OrePlacements$PlacedOre",
        remap = false, priority = 1500)
public abstract class CavesNotCliffsDeepOrePlacementMixin {
    @Redirect(
            method = {"place", "samplePlacementOrigins"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118OrePlacements$WorldAccess;minBuildHeight()I"
            ),
            require = 0,
            remap = false
    )
    private int arcaneCore$extendedMinHeight(Object access) {
        return WorldHeightAPI.getMinY();
    }

    @Redirect(
            method = {"place", "samplePlacementOrigins"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118OrePlacements$WorldAccess;maxBuildHeight()I"
            ),
            require = 0,
            remap = false
    )
    private int arcaneCore$extendedMaxHeight(Object access) {
        return WorldHeightAPI.getMaxY();
    }
}
