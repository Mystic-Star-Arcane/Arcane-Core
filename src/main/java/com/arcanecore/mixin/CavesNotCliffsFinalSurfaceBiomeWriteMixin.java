package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Guards the last Caves surface-biome write before REID or the vanilla byte
 * array can persist a vertical cave biome as the X/Z surface biome.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkSlicer",
        remap = false, priority = 3000)
public abstract class CavesNotCliffsFinalSurfaceBiomeWriteMixin {
    @Redirect(
            method = "projectSurfaceBiomes(Lnet/celestiald/cavesnotcliffs/worldgen/v118/TerrainColumn;"
                    + "Lnet/minecraft/world/chunk/Chunk;)V",
            at = @At(value = "INVOKE", target =
                    "Lnet/celestiald/cavesnotcliffs/world/ExtendedBiomeStorageCompat;"
                            + "replaceSurfaceBiomes(Lnet/minecraft/world/chunk/Chunk;[I)Z"),
            remap = false,
            require = 0
    )
    private static boolean arcaneCore$repairBeforeStorage(Chunk chunk, int[] biomeIds) {
        CaveBiomesSurfaceBiomeCompat.repairSurfaceBiomeIds(chunk, biomeIds);
        // Returning false deliberately falls through to Caves' legacy byte
        // array path when REID is absent. The array has already been repaired.
        return ReidBiomeCompat.replaceBiomeIds(chunk, biomeIds);
    }
}
