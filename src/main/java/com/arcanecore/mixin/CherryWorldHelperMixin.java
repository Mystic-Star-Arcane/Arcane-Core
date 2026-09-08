package com.arcanecore.mixin;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import suike.suikecherry.world.WorldHelper;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes Cherry use REID's full biome storage instead of the legacy byte array
 * exposed by Chunk#getBiomeArray().
 */
@Mixin(value = WorldHelper.class, remap = false)
public abstract class CherryWorldHelperMixin {

    /**
     * @author arcane_core
     * @reason Chunk#getBiomeArray() is replaced by REID with a compatibility
     *         placeholder; World#getBiome(BlockPos) returns the real biome.
     */
    @Inject(method = "getBiomeId", at = @At("HEAD"), cancellable = true, remap = false)
    private static void arcaneCore$getBiomeId(World world, BlockPos pos,
                                               CallbackInfoReturnable<Integer> cir) {
        if (!world.isBlockLoaded(pos)) {
            cir.setReturnValue(1);
            return;
        }
        cir.setReturnValue(Biome.getIdForBiome(world.getBiome(pos)));
    }
}
