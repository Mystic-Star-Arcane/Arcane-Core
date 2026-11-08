package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keeps pixel-buffer offsets from being interpreted as client-memory pointers. */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.glsm.GLStateManager", remap = false)
public abstract class ActiniumPixelPackReadMixin {
    @Redirect(
            method = "glGetTexImage(IIIIJ)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/gtnewhorizons/angelica/glsm/GLStateManager;suspendPixelPackBuffer()V",
                    remap = false),
            require = 0,
            remap = false
    )
    private static void arcaneCore$keepPixelPackBufferBound() {
        // The long argument is an offset into the currently bound PBO.
    }
}
