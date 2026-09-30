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

/** Stops Lush/Dripstone virtual biomes from leaking into the surface. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.VirtualBiomeResolverRegistry",
        remap = false, priority = 2000)
public abstract class CavesNotCliffsSurfaceVirtualBiomeGuardMixin {
    @Inject(
            method = "resolve(Lnet/minecraft/world/World;IIILnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0
    )
    private static void arcaneCore$keepSurfaceBiome(World world, int x, int y,
            int z, Biome base, CallbackInfoReturnable<Biome> cir) {
        if (base != null && CaveBiomesSurfaceBiomeCompat
                .isSurfacePositionIfLoaded(world, x, y, z)) {
            if (!ReidBiomeCompat.isErrorBiome(base)
                    && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(base)) {
                cir.setReturnValue(base);
                return;
            }
            Biome repaired = CaveBiomesSurfaceBiomeCompat.recoverSurfaceBiome(
                    world, x, y, z, base, base);
            cir.setReturnValue(repaired == null ? base : repaired);
        }
    }
}
