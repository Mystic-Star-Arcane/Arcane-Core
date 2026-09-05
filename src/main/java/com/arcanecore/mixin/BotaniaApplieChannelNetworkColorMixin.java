package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaApplieSparkColorSupport;
import nyonio.entity.EntityChannelSpark;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents channel sparks with different colors from joining one network. */
@Pseudo
@Mixin(targets = "nyonio.channel.ChannelSparkNetwork", remap = false)
public abstract class BotaniaApplieChannelNetworkColorMixin {
    @Inject(method = "connect(Lnyonio/entity/EntityChannelSpark;"
                    + "Lnyonio/entity/EntityChannelSpark;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void arcaneCore$filterDifferentColorsOnConnect(
            EntityChannelSpark first, EntityChannelSpark second, CallbackInfo ci) {
        if (!BotaniaApplieSparkColorSupport.sameNetwork(first, second)) {
            ci.cancel();
        }
    }

    @Inject(method = "sameSparkNetwork(Lnyonio/entity/EntityChannelSpark;"
                    + "Lnyonio/entity/EntityChannelSpark;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void arcaneCore$filterDifferentColorsOnBridge(
            EntityChannelSpark first, EntityChannelSpark second,
            CallbackInfoReturnable<Boolean> cir) {
        if (!BotaniaApplieSparkColorSupport.sameNetwork(first, second)) {
            cir.setReturnValue(false);
        }
    }
}
