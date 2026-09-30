package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Restores NuclearCraft's top/filler blocks after Caves' native surface pass. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 1800)
public abstract class CavesNotCliffsNuclearWastelandSurfaceMixin {
    @Inject(
            method = "generateChunk(II)Lnet/minecraft/world/chunk/Chunk;",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void arcaneCore$restoreNuclearSurface(int chunkX, int chunkZ,
            CallbackInfoReturnable<Chunk> cir) {
        Chunk chunk = cir.getReturnValue();
        if (chunk == null) {
            return;
        }
        for (int localX = 0; localX < 16; ++localX) {
            for (int localZ = 0; localZ < 16; ++localZ) {
                int height = chunk.getHeightValue(localX, localZ);
                if (height <= net.celestiald.cavebiomes.api.WorldHeightAPI.getMinY()) {
                    continue;
                }
                int surfaceY = height - 1;
                int blockX = (chunkX << 4) + localX;
                int blockZ = (chunkZ << 4) + localZ;
                // The completed chunk projection is the cheapest authoritative
                // surface result. Only fall back to the native column slot when
                // the extended biome storage is unavailable or not ready yet.
                Biome stored = ReidBiomeCompat.biomeAt(chunk, localX, localZ);
                Biome wasteland = CavesNotCliffsNativeProjectionCompat
                        .resolveNuclearWasteland(stored);
                if (wasteland == null) {
                    wasteland = CavesNotCliffsNativeProjectionCompat
                            .resolveNuclearSurfaceBiome(this, blockX, blockZ, stored);
                }
                IBlockState registeredTop = CavesNotCliffsNativeProjectionCompat
                        .nuclearWastelandTopBlock();
                if (!CavesNotCliffsNativeProjectionCompat
                        .isNuclearWastelandBiome(wasteland)
                        || (registeredTop == null && wasteland.topBlock == null)) {
                    continue;
                }
                IBlockState top = registeredTop == null ? wasteland.topBlock : registeredTop;
                BlockPos surface = new BlockPos(blockX, surfaceY, blockZ);
                IBlockState current = chunk.getBlockState(surface);
                if (current == null || current.getBlock() == net.minecraft.init.Blocks.AIR
                        || current.getMaterial().isLiquid() || top.equals(current)) {
                    continue;
                }
                chunk.setBlockState(surface, top);
            }
        }
    }
}
