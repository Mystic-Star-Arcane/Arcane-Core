package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies AE2-style CUTOUT rendering while allowing a translucent submodel. */
@Pseudo
@Mixin(targets = "net.minecraft.block.Block", remap = false, priority = 1800)
public abstract class TransparentMachineBlockRenderMixin {
    @Inject(
            method = "func_180664_k()Lnet/minecraft/util/BlockRenderLayer;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentRenderLayer(
            CallbackInfoReturnable<BlockRenderLayer> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget((Block) (Object) this)) {
            callbackInfo.setReturnValue(BlockRenderLayer.CUTOUT);
        }
    }

    @Inject(
            method = "canRenderInLayer(Lnet/minecraft/block/state/IBlockState;"
                    + "Lnet/minecraft/util/BlockRenderLayer;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$allowCutoutAndTranslucentLayers(
            IBlockState state, BlockRenderLayer layer,
            CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(layer == BlockRenderLayer.CUTOUT
                    || layer == BlockRenderLayer.TRANSLUCENT);
        }
    }
}
