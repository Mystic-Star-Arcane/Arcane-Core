package com.arcanecore.mixin;

import com.arcanecore.client.XRayAutoMining;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.xray.xray.Controller", remap = false)
public abstract class XRayAutoMiningSessionMixin {
    @Inject(method = {"toggleDrawOres()V", "shutdownExecutor()V"},
            at = @At("RETURN"), remap = false, require = 2, allow = 2)
    private static void arcaneCore$resetMiningSession(CallbackInfo callback) {
        XRayAutoMining.resetSession();
    }
}
