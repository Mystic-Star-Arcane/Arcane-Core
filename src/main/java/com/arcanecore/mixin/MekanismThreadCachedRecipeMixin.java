package com.arcanecore.mixin;

import com.arcanecore.mekanism.MekanismThreadUpgradeSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.IntSupplier;

/** Applies the thread multiplier to Mekanism's maximum recipe operations. */
@Pseudo
@Mixin(targets = "mekanism.common.recipe.cache.CachedRecipe", remap = false)
public abstract class MekanismThreadCachedRecipeMixin {
    @Inject(method = "process", at = @At("HEAD"), require = 0, remap = false)
    private void arcaneCore$ensureThreadOperations(CallbackInfo callback) {
        MekanismThreadUpgradeSupport.ensureBaselineScaling(this);
    }

    @Inject(method = "setBaselineMaxOperations", at = @At("RETURN"),
            require = 0, remap = false)
    private void arcaneCore$wrapThreadOperations(
            IntSupplier baseline, CallbackInfoReturnable<?> callback) {
        Object machine = MekanismThreadUpgradeSupport.findCapturedMachine(baseline);
        if (machine != null
                && MekanismThreadUpgradeSupport.isSingleBlockOwner(machine)) {
            MekanismThreadUpgradeSupport.wrapBaselineSupplier(this, baseline, machine);
        }
    }
}
