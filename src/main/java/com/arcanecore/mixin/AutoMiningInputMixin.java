package com.arcanecore.mixin;

import com.arcanecore.client.AutoMiningInputBridge;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Run inside vanilla's held-attack loop so vanilla does not cancel mining every tick. */
@Mixin(value = Minecraft.class, remap = false)
public abstract class AutoMiningInputMixin {
    @Inject(method = {"sendClickBlockToController(Z)V", "func_147115_a(Z)V"},
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void arcaneCore$mineHighlightedBlock(boolean manualAttack, CallbackInfo callback) {
        if (AutoMiningInputBridge.handleMining(manualAttack)) callback.cancel();
    }
}
