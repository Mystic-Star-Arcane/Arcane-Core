package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * REID keeps the legacy Biome.getBiome(int) path safe by returning its
 * diagnostic biome for IDs that exceed vanilla's byte range. Caves and
 * third-party biome displays still legitimately call that path, so resolve
 * the extended registry ID before the diagnostic value escapes.
 */
@Pseudo
@Mixin(targets = "net.minecraft.world.biome.Biome", remap = false, priority = 3000)
public abstract class ReidBiomeLookupMixin {
    @Inject(
            method = {
                    "getBiome(I)Lnet/minecraft/world/biome/Biome;",
                    "func_185355_a(I)Lnet/minecraft/world/biome/Biome;"
            },
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private static void arcaneCore$resolveExtendedBiome(int id,
            CallbackInfoReturnable<Biome> cir) {
        Biome original = cir.getReturnValue();
        if (!ReidBiomeCompat.isErrorBiome(original)) {
            return;
        }
        Biome resolved = ReidBiomeCompat.biomeFromId(id);
        if (resolved != null && !ReidBiomeCompat.isErrorBiome(resolved)) {
            cir.setReturnValue(resolved);
        }
    }
}
