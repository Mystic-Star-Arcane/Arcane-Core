package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the existing Caves terrain-column look-ahead populated on linear walks. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsColumnPrefetchMixin {
    @Inject(method = "generateChunk(II)Lnet/minecraft/world/chunk/Chunk;",
            at = @At("HEAD"), remap = false, require = 0)
    private void arcane$prefetchColumns(int chunkX, int chunkZ,
            CallbackInfoReturnable<Chunk> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        CavesNotCliffsPerformanceCompat.prefetchNextColumns(this, chunkX, chunkZ);
    }
}
