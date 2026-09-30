package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copies Caves' extended surface IDs into REID before its byte-array guard runs. */
@Mixin(value = Chunk.class, priority = 3000)
public abstract class CaveBiomesReidBiomeStorageMixin {
    @Inject(method = "setBiomeArray([B)V", at = @At("HEAD"), require = 0,
            remap = false)
    private void arcaneCore$writeExtendedBiomes(byte[] ignored, CallbackInfo ci) {
        ReidBiomeCompat.applyStagedBiomeIds((Chunk) (Object) this);
    }
}
