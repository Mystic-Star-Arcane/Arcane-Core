package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.cavesnotcliffs.MesaPlateauBiomeGuard;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps Lush/Dripstone from changing surface gameplay and color queries. */
@Pseudo
@Mixin(targets = "net.minecraft.world.World", remap = false, priority = 2000)
public abstract class CaveBiomesSurfaceBiomeWorldMixin {
    @Inject(
            method = {"getBiome", "func_180494_b", "getBiomeForCoordsBody"},
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$keepStoredSurfaceBiome(BlockPos pos,
            CallbackInfoReturnable<Biome> cir) {
        if (pos == null) {
            return;
        }
        World world = (World) (Object) this;
        Biome resolved = cir.getReturnValue();
        Biome filtered = MesaPlateauBiomeGuard.filterBiome(world, pos.getX(), pos.getZ(),
                resolved, null);
        if (filtered != resolved) {
            cir.setReturnValue(filtered);
            resolved = filtered;
        }
        if (pos.getY() != 0 && !CaveBiomesSurfaceBiomeCompat.isSurfacePositionIfLoaded(
                world, pos.getX(), pos.getY(), pos.getZ())) {
            return;
        }

        // The native Caves generator writes one authoritative X/Z surface
        // biome. Always prefer it for a surface query: an ocean/deep-ocean
        // result is just as wrong here as a leaked Lush Caves result.
        Biome canonical = CaveBiomesSurfaceBiomeCompat
                .getCanonicalSurfaceBiome(world, pos.getX(), pos.getZ());
        canonical = MesaPlateauBiomeGuard.filterBiome(world, pos.getX(), pos.getZ(),
                canonical, resolved);
        if (canonical != null && !ReidBiomeCompat.isErrorBiome(canonical)
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(canonical)) {
            cir.setReturnValue(canonical);
            return;
        }
        if (resolved != null && !ReidBiomeCompat.isErrorBiome(resolved)
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(resolved)) {
            return;
        }
        Biome repaired = CaveBiomesSurfaceBiomeCompat.recoverSurfaceBiome(
                world, pos.getX(), pos.getY(), pos.getZ(), resolved, null);
        if (repaired != null && repaired != resolved
                && !ReidBiomeCompat.isErrorBiome(repaired)) {
            cir.setReturnValue(repaired);
        }
    }
}
