package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat;
import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** Replaces Caves' repeated 3x3 virtual-biome scan with an immutable-column cache. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsBiomeDecorationUnionMixin {
    @Inject(method = "decorationBiomeUnion(II)Ljava/util/Set;", at = @At("HEAD"),
            cancellable = true, remap = false, require = 0)
    private void arcane$collectCached(int centerChunkX, int centerChunkZ,
            CallbackInfoReturnable<Set<?>> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        Set<?> result = CavesNotCliffsPerformanceCompat.collectDecorationBiomes(
                this, centerChunkX, centerChunkZ);
        if (result != null) {
            Set<?> filtered = result;
            if (CavesNotCliffsNativeProjectionCompat.isMagicalForestAt(
                    this, centerChunkX, centerChunkZ)) {
                filtered = CavesNotCliffsNativeProjectionCompat
                        .filterJungleDecorationBiomes(filtered);
            }
            cir.setReturnValue(filtered);
        }
    }
}
