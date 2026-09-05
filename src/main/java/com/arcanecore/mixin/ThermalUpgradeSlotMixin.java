package com.arcanecore.mixin;

import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.gui.slot.SlotAugment;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recalculates the slot-driven machine level when an original augment slot is emptied. */
@Mixin(value = SlotAugment.class, remap = false)
public abstract class ThermalUpgradeSlotMixin {
@Shadow(remap = false)
   IAugmentable myTile;

    @Shadow(remap = false)
    public abstract int getSlotIndex();

    @Inject(method = "getStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$guardStaleSlotRead(CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (myTile == null || getSlotIndex() < 0
                || getSlotIndex() >= myTile.getAugmentSlots().length) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$rejectStaleSlotInsert(ItemStack stack,
                                                   CallbackInfoReturnable<Boolean> callbackInfo) {
        if (myTile == null || getSlotIndex() < 0
                || getSlotIndex() >= myTile.getAugmentSlots().length) {
            callbackInfo.setReturnValue(Boolean.FALSE);
        }
    }

    @Inject(method = "putStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$ignoreStaleSlotWrite(ItemStack stack, CallbackInfo callbackInfo) {
        if (myTile == null || getSlotIndex() < 0
                || getSlotIndex() >= myTile.getAugmentSlots().length) {
            callbackInfo.cancel();
        }
    }

    @Inject(method = "decrStackSize", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$ignoreStaleSlotRemoval(int amount,
                                                     CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (myTile == null || getSlotIndex() < 0
                || getSlotIndex() >= myTile.getAugmentSlots().length) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "decrStackSize", at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshLevelAfterRemoval(int amount,
                                                      CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (myTile instanceof TileAugmentableSecure) {
            myTile.updateAugmentStatus();
            if (myTile instanceof TileEntity) {
                ((TileEntity) myTile).markDirty();
            }
        }
    }
}
