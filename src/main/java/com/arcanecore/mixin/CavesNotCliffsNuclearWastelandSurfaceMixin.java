package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import com.arcanecore.compat.cavesnotcliffs.ReidBiomeCompat;
import com.arcanecore.compat.height.WorldHeightCompat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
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
            method = {
                    "generateChunk(II)Lnet/minecraft/world/chunk/Chunk;",
                    "func_185932_a(II)Lnet/minecraft/world/chunk/Chunk;"
            },
            at = @At("RETURN"),
            require = 1,
            remap = false
    )
    private void arcaneCore$restoreNuclearSurface(int chunkX, int chunkZ,
            CallbackInfoReturnable<Chunk> cir) {
        Chunk chunk = cir.getReturnValue();
        if (chunk == null) {
            return;
        }
        IBlockState registeredTop = CavesNotCliffsNativeProjectionCompat
                .nuclearWastelandTopBlock();
        for (int localX = 0; localX < 16; ++localX) {
            for (int localZ = 0; localZ < 16; ++localZ) {
                int blockX = (chunkX << 4) + localX;
                int blockZ = (chunkZ << 4) + localZ;
                // The immutable native surface slot is authoritative. Stored
                // biome storage can still contain the old overlay result when
                // the chunk was produced before the projection table finished
                // installing, so it must not decide the top block first.
                Biome wasteland = CavesNotCliffsNativeProjectionCompat
                        .resolveNuclearSurfaceBiome(this, blockX, blockZ, null);
                if (wasteland == null) {
                    Biome stored = ReidBiomeCompat.biomeAt(chunk, localX, localZ);
                    wasteland = CavesNotCliffsNativeProjectionCompat
                            .resolveNuclearWasteland(stored);
                }
                if (!CavesNotCliffsNativeProjectionCompat
                        .isNuclearWastelandBiome(wasteland)
                        || (registeredTop == null && wasteland.topBlock == null)) {
                    continue;
                }
                IBlockState top = registeredTop == null ? wasteland.topBlock : registeredTop;
                int minY = WorldHeightCompat.minY(chunk.getWorld());
                int maxY = WorldHeightCompat.maxYExclusive(chunk.getWorld());
                int surfaceY = chunk.getPrecipitationHeight(
                        new BlockPos(blockX, minY, blockZ)).getY() - 1;
                if (surfaceY < minY || surfaceY >= maxY) {
                    continue;
                }
                BlockPos surface = new BlockPos(blockX, surfaceY, blockZ);
                IBlockState current = chunk.getBlockState(surface);
                if (current != null && current.getBlock() == Blocks.SAND
                        && !top.equals(current)) {
                    chunk.setBlockState(surface, top);
                }
            }
        }
    }
}
