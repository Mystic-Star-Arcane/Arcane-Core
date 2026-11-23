package com.arcanecore.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes XRay refresh when the player changes height, not only X/Z. */
@Pseudo
@Mixin(targets = "com.xray.xray.Controller", remap = false)
public abstract class XRayControllerVerticalScanMixin {
    @Shadow private static Vec3i lastPlayerPos;

    @Inject(method = "playerHasMoved()Z", at = @At("RETURN"), cancellable = true, remap = false)
    private static void arcaneCore$includeVerticalMovement(CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() || lastPlayerPos == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player != null
                && lastPlayerPos.getY() != minecraft.player.getPosition().getY()) {
            callback.setReturnValue(true);
        }
    }
}
