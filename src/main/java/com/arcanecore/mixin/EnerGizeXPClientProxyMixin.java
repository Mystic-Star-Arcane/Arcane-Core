package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPDisabledContent;
import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Avoids client model registration for entries intentionally left unregistered. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.proxy.ClientProxy", remap = false)
public abstract class EnerGizeXPClientProxyMixin {
    @Inject(
            method = "registerItemRenderer(Lnet/minecraft/item/Item;ILjava/lang/String;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private void arcaneCore$skipDisabledItemRenderer(
            Item item, int metadata, String variant, CallbackInfo callbackInfo) {
        if (EnerGizeXPDisabledContent.isDisabled(item)) {
            callbackInfo.cancel();
        }
    }
}
