package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps Caves' native 1.18 ore pass independent from the optional 1.12
 * vanilla-ore suppression event. Caves has its own ore catalog and uses the
 * Forge event only as a compatibility gate; Ore Stone Variants otherwise
 * denies the same event types to suppress the legacy positive-Y pass.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ForgeWorldgenEvents",
        remap = false, priority = 2200)
public abstract class CavesNotCliffsNativeOreGateMixin {
    @Inject(method = "allowOre", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$allowNativeOre(@Coerce Object ore,
            CallbackInfoReturnable<Boolean> cir) {
        if (ore != null) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }
}
