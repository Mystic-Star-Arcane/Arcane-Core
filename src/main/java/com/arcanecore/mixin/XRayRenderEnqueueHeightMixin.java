package com.arcanecore.mixin;

import com.arcanecore.compat.xray.XRayHeightScan;
import com.xray.utils.WorldRegion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uses each section's own Y coordinate instead of an absolute Y as an array index. */
@Pseudo
@Mixin(targets = "com.xray.xray.RenderEnqueue", remap = false)
public abstract class XRayRenderEnqueueHeightMixin {
    @Shadow @Final private WorldRegion box;

    @Inject(method = "blockFinder()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$scanActualSectionHeights(CallbackInfo callback) {
        XRayHeightScan.scan(box);
        callback.cancel();
    }
}
