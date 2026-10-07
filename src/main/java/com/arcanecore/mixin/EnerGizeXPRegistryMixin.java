package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPDisabledContent;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents the selected EnerGizeXP blocks and items from entering Forge registries. */
@Mixin(value = ForgeRegistry.class, remap = false)
public abstract class EnerGizeXPRegistryMixin {
    @Inject(
            method = "register",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$skipDisabledEnerGizeXPEntry(
            IForgeRegistryEntry<?> entry, CallbackInfo callbackInfo) {
        if (EnerGizeXPDisabledContent.isDisabled(entry)) {
            callbackInfo.cancel();
        }
    }
}
