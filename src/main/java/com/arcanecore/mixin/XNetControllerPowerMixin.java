package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps XNet controllers operational without requiring RF in their internal
 * energy buffer.  The controller still performs its normal network and
 * channel processing; only the energy gate/consumption is bypassed.
 */
@Mixin(targets = "mcjty.xnet.blocks.controller.TileEntityController", remap = false)
@Pseudo
public abstract class XNetControllerPowerMixin {
    @Inject(
            method = "checkAndConsumeRF(I)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private void arcaneCore$controllerAlwaysPowered(
            int amount, CallbackInfoReturnable<Boolean> callbackInfo) {
        callbackInfo.setReturnValue(true);
    }
}
