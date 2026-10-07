package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the extra registered block its Ultimate tile configuration. */
@Pseudo
@Mixin(targets = EnerGizeXPConvertorCompat.XP_BLOCK_CLASS, remap = false)
public abstract class EnerGizeXPUltimateBlockMixin {
    @Inject(
            method = "func_149915_a(Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$createUltimateTile(
            World world, int meta, CallbackInfoReturnable<TileEntity> callbackInfo) {
        if (EnerGizeXPConvertorCompat.isUltimateBlock((Block) (Object) this)) {
            TileEntity tile = EnerGizeXPConvertorCompat.createUltimateTile();
            if (tile != null) {
                callbackInfo.setReturnValue(tile);
            }
        }
    }
}
