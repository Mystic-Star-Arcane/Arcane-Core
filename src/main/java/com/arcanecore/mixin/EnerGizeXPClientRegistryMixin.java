package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPClientCompat;
import net.minecraftforge.client.event.ModelRegistryEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers the Ultimate converter after EnerGizeXP has registered its models. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.registry.RegistryHandler", remap = false)
public abstract class EnerGizeXPClientRegistryMixin {
    @Inject(
            method = "onModelRegister(Lnet/minecraftforge/client/event/ModelRegistryEvent;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcaneCore$registerUltimateModel(
            ModelRegistryEvent event, CallbackInfo callbackInfo) {
        EnerGizeXPClientCompat.registerUltimateModel();
    }
}
