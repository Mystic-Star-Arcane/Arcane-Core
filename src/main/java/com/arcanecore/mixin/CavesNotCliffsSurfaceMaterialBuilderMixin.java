package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Records final material writes without touching Caves' terrain implementation. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.TerrainColumn$Builder",
        remap = false, priority = 2100)
public abstract class CavesNotCliffsSurfaceMaterialBuilderMixin {
    @Inject(
            method = "setMaterialId(IIII)Lnet/celestiald/cavesnotcliffs/worldgen/v118/TerrainColumn$Builder;",
            at = @At("HEAD"), require = 0, remap = false)
    private void arcaneCore$recordMaterial(int localX, int worldY, int localZ,
            int materialId, CallbackInfoReturnable<Object> cir) {
        CaveBiomesSurfaceBiomeCompat.recordGeneratedMaterial(
                this, localX, worldY, localZ, materialId);
    }
}
