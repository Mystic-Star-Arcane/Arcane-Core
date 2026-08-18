package com.arcanecore.mixin;

import com.arcanecore.thermal.ReceptionCoilLogic;
import cofh.api.core.IAugmentable;
import cofh.thermalexpansion.block.machine.TileMachineBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies coil scaling to Thermal machine storage, speed, and energy use. */
@Mixin(value = TileMachineBase.class, remap = false)
public abstract class TileMachineBaseMixin {
    @Shadow(remap = false)
    private int processRem;

    @Shadow(remap = false)
    protected abstract int calcEnergy();

    @Inject(method = "update", at = @At("HEAD"), remap = false)
    private void arcaneCore$refreshReceptionCoilStorage(CallbackInfo callbackInfo) {
        ReceptionCoilLogic.refreshEnergyStorage((IAugmentable) (Object) this);
    }

    @Inject(method = "processTick", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$applyReceptionCoilPower(CallbackInfoReturnable<Integer> callbackInfo) {
        IAugmentable tile = (IAugmentable) (Object) this;
        if (!ReceptionCoilLogic.hasCoils(tile)) {
            return;
        }
        if (processRem <= 0) {
            callbackInfo.setReturnValue(0);
            return;
        }

        int baseEnergy = calcEnergy();
        if (baseEnergy <= 0) {
            callbackInfo.setReturnValue(0);
            return;
        }

        double energyMultiplier = ReceptionCoilLogic.energyMultiplier(tile);
        // refreshEnergyStorage applies PowerFormula/PowerValue to EnergyConfig.maxPower,
        // so calcEnergy() already returns the upgraded processing power.
        int progress = Math.min(processRem, baseEnergy);
        int energyUsed = ReceptionCoilLogic.scale(progress, energyMultiplier);
        int available = ReceptionCoilLogic.getEnergyStored(tile);
        if (energyUsed > available) {
            energyUsed = available;
            progress = Math.min(processRem, (int) Math.floor(energyUsed / energyMultiplier));
        }
        if (energyUsed <= 0 || progress <= 0) {
            callbackInfo.setReturnValue(0);
            return;
        }

        ReceptionCoilLogic.setEnergyStored(tile, available - energyUsed);
        processRem -= progress;
        callbackInfo.setReturnValue(energyUsed);
    }
}
