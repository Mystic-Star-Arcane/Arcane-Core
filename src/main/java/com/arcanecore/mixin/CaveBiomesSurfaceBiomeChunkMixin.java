package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.cavesnotcliffs.MesaPlateauBiomeGuard;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps vertical Lush/Dripstone results out of surface biome queries. */
@Pseudo
@Mixin(targets = "net.minecraft.world.chunk.Chunk", remap = false, priority = 2000)
public abstract class CaveBiomesSurfaceBiomeChunkMixin {
    @Inject(
            method = {"getBiome", "func_177411_a"},
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$useStoredSurfaceBiome(
            BlockPos pos, BiomeProvider provider,
            CallbackInfoReturnable<Biome> cir) {
        if (pos == null) {
            return;
        }
        Chunk chunk = (Chunk) (Object) this;
        int localX = pos.getX() & 15;
        int localZ = pos.getZ() & 15;
        boolean surfaceQuery = pos.getY() == 0
                || CaveBiomesSurfaceBiomeCompat.isSurfacePosition(chunk, pos);
        if (!surfaceQuery) {
            return;
        }
        Biome canonical = CaveBiomesSurfaceBiomeCompat.getCanonicalSurfaceBiome(
                chunk.getWorld(), pos.getX(), pos.getZ());
        canonical = MesaPlateauBiomeGuard.filterBiome(chunk.getWorld(),
                pos.getX(), pos.getZ(), canonical, null);
        if (canonical != null && !ReidBiomeCompat.isErrorBiome(canonical)
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(canonical)) {
            cir.setReturnValue(canonical);
            return;
        }
        Biome stored = ReidBiomeCompat.biomeAt(chunk, localX, localZ);
        if (stored != null && !ReidBiomeCompat.isErrorBiome(stored)
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(stored)) {
            cir.setReturnValue(stored);
        }
    }

    @Inject(
            method = {"getBiome", "func_177411_a"},
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$keepStoredSurfaceBiome(
            BlockPos pos, BiomeProvider provider,
            CallbackInfoReturnable<Biome> cir) {
        if (pos == null) {
            return;
        }
        Chunk chunk = (Chunk) (Object) this;
        boolean surfaceQuery = pos.getY() == 0
                || CaveBiomesSurfaceBiomeCompat.isSurfacePosition(chunk, pos);
        if (!surfaceQuery) {
            return;
        }
        Biome canonical = CaveBiomesSurfaceBiomeCompat.getCanonicalSurfaceBiome(
                chunk.getWorld(), pos.getX(), pos.getZ());
        canonical = MesaPlateauBiomeGuard.filterBiome(chunk.getWorld(),
                pos.getX(), pos.getZ(), canonical, null);
        if (canonical != null && !ReidBiomeCompat.isErrorBiome(canonical)
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(canonical)) {
            cir.setReturnValue(canonical);
            return;
        }
        Biome resolved = cir.getReturnValue();
        resolved = MesaPlateauBiomeGuard.filterBiome(chunk.getWorld(),
                pos.getX(), pos.getZ(), resolved, null);
        if (resolved != cir.getReturnValue()) {
            cir.setReturnValue(resolved);
        }
        if (ReidBiomeCompat.isErrorBiome(resolved)) {
            Biome actual = ReidBiomeCompat.biomeAt(chunk,
                    pos.getX() & 15, pos.getZ() & 15);
            if (actual != null && !ReidBiomeCompat.isErrorBiome(actual)) {
                resolved = actual;
                cir.setReturnValue(actual);
            }
        }
        if (resolved != null && !ReidBiomeCompat.isErrorBiome(resolved)
                && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(resolved)) {
            return;
        }
        Biome repaired = CaveBiomesSurfaceBiomeCompat.recoverSurfaceBiome(
                chunk, pos.getX(), pos.getZ(), resolved);
        if (repaired != resolved) {
            cir.setReturnValue(repaired);
        }
    }
}
