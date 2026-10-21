package com.arcanecore.mixin;

import com.arcanecore.compat.thaumcraft.ArcaneFluxRiftControl;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.common.entities.EntityFluxRift;

/** Marks negative stability written by a player device. */
@Mixin(value = EntityFluxRift.class, remap = false)
public abstract class ThaumcraftDeviceRiftCollapseMixin {
    @Inject(method = "setRiftStability", at = @At("HEAD"), remap = false)
    private void arcaneCore$markExternalStabilityChange(float stability,
                                                         CallbackInfo callbackInfo) {
        EntityFluxRift rift = (EntityFluxRift) (Object) this;
        ArcaneFluxRiftControl.State state = ArcaneFluxRiftControl.state(rift);
        float previous = ((ThaumcraftFluxRiftAccessor) rift).arcaneCore$getStability();
        if (!state.isNaturalTick() && stability < previous) {
            ArcaneFluxRiftControl.rememberDeviceCollapse(rift);
        }
    }
}



