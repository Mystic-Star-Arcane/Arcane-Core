package com.arcanecore.mixin;

import com.arcanecore.mekanism.MekanismThreadUpgradeSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Adjusts the thread-upgrade tooltip for ordinary single-block machines. */
@Pseudo
@Mixin(targets = "mekanism.common.Upgrade", remap = false)
public abstract class MekanismThreadUpgradeInfoMixin {
    @Inject(method = "getInstalled(Lmekanism/common/base/IUpgradeTile;)I",
            at = @At("RETURN"), require = 0, remap = false)
    private void arcaneCore$captureDisplayTile(
            @Coerce Object tile, CallbackInfoReturnable<Integer> callback) {
        MekanismThreadUpgradeSupport.captureThreadDisplay(this, tile);
    }

    @Inject(method = "getMaxInstalled()I", at = @At("RETURN"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$displaySmallMachineLimit(
            CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(MekanismThreadUpgradeSupport.adjustThreadMaxInstalled(
                this, callback.getReturnValueI()));
    }

    @Inject(method = "getInstalled(Lmekanism/common/base/IUpgradeTile;)I",
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void arcaneCore$displaySmallMachineInstalled(
            @Coerce Object tile, CallbackInfoReturnable<Integer> callback) {
        if (MekanismThreadUpgradeSupport.isThreadUpgrade(this)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(tile)) {
            callback.setReturnValue(Math.min(2, callback.getReturnValueI()));
        }
    }

    @Inject(method = "getInfo(Lmekanism/common/base/IUpgradeTile;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void arcaneCore$displayThreadEffect(
            @Coerce Object tile, CallbackInfoReturnable<List> callback) {
        if (MekanismThreadUpgradeSupport.isThreadUpgrade(this)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(tile)) {
            callback.setReturnValue(MekanismThreadUpgradeSupport.replaceThreadInfo(
                    callback.getReturnValue(), tile));
        }
    }

    @Inject(method = "getMultScaledInfo(Lmekanism/common/base/IUpgradeTile;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void arcaneCore$displayThreadScaledEffect(
            @Coerce Object tile, CallbackInfoReturnable<List> callback) {
        if (MekanismThreadUpgradeSupport.isThreadUpgrade(this)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(tile)) {
            callback.setReturnValue(MekanismThreadUpgradeSupport.replaceThreadInfo(
                    callback.getReturnValue(), tile));
        }
    }
}
