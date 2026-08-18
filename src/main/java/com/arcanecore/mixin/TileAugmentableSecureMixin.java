package com.arcanecore.mixin;

import com.arcanecore.thermal.ReceptionCoilLogic;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.thermalexpansion.block.machine.TileMachineBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Allows the custom coils through the same machinePower validation path. */
@Mixin(value = TileAugmentableSecure.class, remap = false)
public abstract class TileAugmentableSecureMixin {
    @Inject(
            method = "isValidAugment(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void arcaneCore$acceptReceptionCoil(ItemStack augment,
                                                CallbackInfoReturnable<Boolean> callbackInfo) {
        Object target = this;
        if (!(target instanceof TileMachineBase) || !ReceptionCoilLogic.isCoil(augment)) {
            return;
        }
        IAugmentable tile = (IAugmentable) target;
        int tier = ReceptionCoilLogic.getTier(augment);
        if (ReceptionCoilLogic.canInstall(tile, tier)) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "installAugmentToSlot", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$installReceptionCoil(int slot,
                                                 CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)) {
            return;
        }
        ItemStack[] slots = ((IAugmentable) this).getAugmentSlots();
        if (slot >= 0 && slot < slots.length && ReceptionCoilLogic.isCoil(slots[slot])) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "updateAugmentStatus", at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshReceptionCoilStorage(CallbackInfo callbackInfo) {
        if ((Object) this instanceof TileMachineBase) {
            ReceptionCoilLogic.refreshEnergyStorage((IAugmentable) (Object) this);
        }
    }
}
