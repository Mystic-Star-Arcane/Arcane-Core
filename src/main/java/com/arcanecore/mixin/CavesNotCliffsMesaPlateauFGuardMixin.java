package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.MesaPlateauBiomeGuard;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Filters Mesa Plateau F from generated surface biomes unless Badlands/Mesa borders it. */
@Pseudo
@Mixin(targets = {
        "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        "net.celestiald.cavesnotcliffs.world.DelegatingFiniteChunkGenerator"
}, remap = false)
public abstract class CavesNotCliffsMesaPlateauFGuardMixin {
    @Inject(method = {"generateChunk(II)Lnet/minecraft/world/chunk/Chunk;",
                    "func_185932_a(II)Lnet/minecraft/world/chunk/Chunk;"},
            at = @At("RETURN"), require = 0, remap = false)
    private void arcaneCore$filterStoredPlateauF(int chunkX, int chunkZ,
            CallbackInfoReturnable<Chunk> cir) {
        MesaPlateauBiomeGuard.filterChunk(cir.getReturnValue());
    }
}
