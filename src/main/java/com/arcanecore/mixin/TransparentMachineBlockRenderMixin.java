package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Routes the requested external machine blocks through Forge's translucent layer. */
@Mixin(value = Block.class, remap = false, priority = 1800)
public abstract class TransparentMachineBlockRenderMixin {
    @Inject(
            method = "getBlockLayer()Lnet/minecraft/util/BlockRenderLayer;",
            at = @At("HEAD"),
            cancellable = true,
            require = 1,
            remap = false
    )
    private void arcaneCore$transparentRenderLayer(
            CallbackInfoReturnable<BlockRenderLayer> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget((Block) (Object) this)) {
            callbackInfo.setReturnValue(BlockRenderLayer.TRANSLUCENT);
        }
    }

    @Inject(
            method = "isTranslucent(Lnet/minecraft/block/state/IBlockState;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 1,
            remap = false
    )
    private void arcaneCore$transparentMaterial(
            IBlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(true);
        }
    }
}
