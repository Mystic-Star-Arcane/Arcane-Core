package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes structure and gameplay biome queries use Caves' native surface projection. */
@Pseudo
@Mixin(targets = "net.minecraft.world.World", remap = false, priority = 2600)
public abstract class CavesNotCliffsWorldSurfaceBiomeMixin {
    @Inject(
            method = {"getBiome", "func_180494_b"},
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$projectNativeSurfaceBiome(BlockPos pos,
            CallbackInfoReturnable<Biome> cir) {
        if (pos == null) {
            return;
        }
        World world = (World) (Object) this;
        if (!CaveBiomesSurfaceBiomeCompat.isSurfacePositionIfLoaded(
                world, pos.getX(), pos.getY(), pos.getZ())) {
            return;
        }
        // Y=64 is not the surface in a vertical world. Sampling it can return
        // Lush/Dripstone and then overwrite a valid surface biome on mountains
        // or deep lowlands. The canonical helper samples the loaded heightmap.
        Biome projected = CaveBiomesSurfaceBiomeCompat
                .getCanonicalSurfaceBiome(world, pos.getX(), pos.getZ());
        if (projected != null
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(projected)
                && !ReidBiomeCompat.isErrorBiome(projected)) {
            cir.setReturnValue(projected);
        }
    }
}
