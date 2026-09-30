package com.arcanecore.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Avoids Fluidlogged's world-position lookup in the client height-map scan. */
@Mixin(value = Chunk.class, priority = 900, remap = false)
public abstract class CaveBiomesFastClientHeightMapMixin {
    @Redirect(
            method = "generateHeightMap()V",
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/world/chunk/Chunk;getBlockLightOpacity(III)I"),
            require = 0,
            remap = false
    )
    private int arcaneCore$intrinsicOpacity(Chunk chunk,
            int localX, int worldY, int localZ) {
        // Height-map construction only needs to know whether the stored block
        // is opaque. It does not need the fluid provider or a BlockPos.
        IBlockState state = chunk.getBlockState(localX, worldY, localZ);
        return state == null ? 0 : state.getLightOpacity();
    }
}
