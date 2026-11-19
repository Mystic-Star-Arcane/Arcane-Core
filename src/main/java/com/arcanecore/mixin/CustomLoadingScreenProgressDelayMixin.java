package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Updates the loading screen without delaying every mod lifecycle event. */
@Pseudo
@Mixin(targets = "alexiil.mc.mod.load.ModLoadingListener", remap = false)
public abstract class CustomLoadingScreenProgressDelayMixin {
    @Redirect(
            method = "doProgress",
            at = @At(value = "INVOKE", target = "Ljava/lang/Thread;sleep(J)V", remap = false),
            require = 1,
            remap = false
    )
    private static void arcaneCore$skipProgressDelay(long milliseconds) {
        // CLS 1.5.9 sleeps unconditionally here, ignoring its smooth_init option.
        // Keep the stage update and the splash renderer's own frame pacing.
    }
}
