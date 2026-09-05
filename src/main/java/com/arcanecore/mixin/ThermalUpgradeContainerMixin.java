package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Restarts an open Thermal GUI after an augment slot mutation. */
@Mixin(value = ContainerTileAugmentable.class, remap = false)
public abstract class ThermalUpgradeContainerMixin {
    @Shadow(remap = false)
    @Final
    protected TileCore baseTile;

    @Inject(method = "detectAndSendChanges", at = @At("RETURN"), remap = false)
    private void arcaneCore$restartAfterAugmentChange(CallbackInfo callbackInfo) {
        ThermalUpgradeGuiRestart.processContainer(
                (ContainerTileAugmentable) (Object) this, baseTile);
    }
}
