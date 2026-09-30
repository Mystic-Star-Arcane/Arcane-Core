package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** Runs Cherry/Wasteland decorators from Caves' native projected biome, not GenLayer. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator", remap = false,
        priority = 1300)
public abstract class CavesNotCliffsNativeBiomeDecorationMixin {
    @Inject(
            method = "decorateModdedBiome(II)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane_core$decorateNativeExternalBiome(int chunkX, int chunkZ,
                                                          CallbackInfo ci) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (CavesNotCliffsNativeProjectionCompat.decorateNativeProjection(
                this, chunkX, chunkZ)) {
            ci.cancel();
            return;
        }
        if (CavesNotCliffsNativeProjectionCompat
                .suppressLegacyExternalDecoration(this, chunkX, chunkZ)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "decorationBiomeUnion(II)Ljava/util/Set;",
            at = @At("RETURN"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane_core$filterNativeExternalDecorationSlots(
            int chunkX, int chunkZ, CallbackInfoReturnable<Set<?>> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        Set<?> filtered = CavesNotCliffsNativeProjectionCompat
                .filterNativeDecorationBiomes(cir.getReturnValue());
        if (filtered != null) {
            cir.setReturnValue(filtered);
        }
    }
}
