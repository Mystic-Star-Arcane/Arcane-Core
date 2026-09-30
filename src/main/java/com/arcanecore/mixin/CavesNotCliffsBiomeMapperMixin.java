package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Connects the external 1.12 biomes to Caves-Not-Cliffs' native biome projection.
 *
 * The native V1.18 climate sampler still chooses the slot (meadow/desert), so the
 * external biome is not painted into arbitrary finished chunks by a legacy GenLayer.
 * The returned biome retains Suike Cherry/NuclearCraft's own properties and
 * decoration while Caves controls the terrain and climate location.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118BiomeMapper", remap = false)
public abstract class CavesNotCliffsBiomeMapperMixin {
    @Inject(method = "fromRegisteredBiomes", at = @At("RETURN"), remap = false, require = 0)
    private static void arcane$installNativeProjection(CallbackInfoReturnable<Object> cir) {
        CavesNotCliffsNativeProjectionCompat.installNativeProjections(cir.getReturnValue());
    }
}
