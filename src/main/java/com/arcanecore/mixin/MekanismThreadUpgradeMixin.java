package com.arcanecore.mixin;

import com.arcanecore.mekanism.MekanismThreadUpgradeSupport;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.LinkedHashSet;
import java.util.Set;

/** Allows the Mekanism multiblock thread upgrade on ordinary machines. */
@Pseudo
@Mixin(targets = "mekanism.common.tile.component.TileComponentUpgrade", remap = false)
public abstract class MekanismThreadUpgradeMixin {
    @Inject(method = "supports(Lmekanism/common/Upgrade;)Z", at = @At("RETURN"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$allowThreadUpgrade(
            @Coerce Object upgrade, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ()
                && MekanismThreadUpgradeSupport.isThreadUpgrade(upgrade)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(this)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "getSupportedTypes", at = @At("RETURN"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$advertiseThreadUpgrade(
            CallbackInfoReturnable<Set> callback) {
        if (!MekanismThreadUpgradeSupport.isSingleBlockOwner(this)) {
            return;
        }
        Object thread = MekanismThreadUpgradeSupport.resolveThreadUpgrade();
        Set supported = callback.getReturnValue();
        if (thread != null && supported != null && !supported.contains(thread)) {
            Set copy = new LinkedHashSet(supported);
            copy.add(thread);
            callback.setReturnValue(copy);
        }
    }

    @Inject(method = "canInstallStack", at = @At("RETURN"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$allowThreadItem(
            ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ()
                && MekanismThreadUpgradeSupport.isThreadItem(stack)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(this)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "getInstallRoom", at = @At("RETURN"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$limitThreadRoom(
            @Coerce Object upgrade, CallbackInfoReturnable<Integer> callback) {
        if (MekanismThreadUpgradeSupport.isThreadUpgrade(upgrade)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(this)) {
            int room = Math.max(0, 2
                    - MekanismThreadUpgradeSupport.getThreadCount(this));
            callback.setReturnValue(Math.min(callback.getReturnValueI(), room));
        }
    }

    @Inject(method = "addUpgrades(Lmekanism/common/Upgrade;II)I", at = @At("HEAD"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$limitThreadInstall(
            @Coerce Object upgrade, int installed, int maxAvailable,
            CallbackInfoReturnable<Integer> callback) {
        if (MekanismThreadUpgradeSupport.isThreadUpgrade(upgrade)
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(this)) {
            callback.setReturnValue(MekanismThreadUpgradeSupport.installThreadUpgrade(
                    this, upgrade, maxAvailable));
        }
    }
}
