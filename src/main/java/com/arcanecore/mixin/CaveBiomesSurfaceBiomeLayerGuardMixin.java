package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stops the vertical layer from replacing a populated surface biome. */
@Pseudo
@Mixin(targets = "net.celestiald.cavebiomes.api.BiomeLayerAPI",
        remap = false, priority = 2000)
public abstract class CaveBiomesSurfaceBiomeLayerGuardMixin {
    @Inject(
            method = "resolve(Lnet/minecraft/world/World;IIILnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false
    )
    private static void arcaneCore$keepSurfaceBiome(World world, int x, int y,
            int z, Biome base, CallbackInfoReturnable<Biome> cir) {
        if (base != null && (y == 0 || CaveBiomesSurfaceBiomeCompat
                .isSurfacePositionIfLoaded(world, x, y, z))) {
            if (!ReidBiomeCompat.isErrorBiome(base)
                    && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(base)) {
                // The incoming biome is already a valid surface result. Do
                // not reflect through Caves/REID just to return the same value.
                cir.setReturnValue(base);
                return;
            }
            Biome surface = CaveBiomesSurfaceBiomeCompat.recoverSurfaceBiome(
                    world, x, y, z, base, base);
            cir.setReturnValue(surface == null ? base : surface);
        }
    }
}
