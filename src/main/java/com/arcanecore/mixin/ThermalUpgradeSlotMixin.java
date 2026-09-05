package com.arcanecore.mixin;

import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.gui.slot.SlotAugment;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guards old SlotAugment instances after a machine's original augment array shrinks. */
@Mixin(value = SlotAugment.class, remap = false)
public abstract class ThermalUpgradeSlotMixin {
    @Unique
    private IAugmentable arcaneCore$myTile;

    @Unique
    private int arcaneCore$slotIndex;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void arcaneCore$captureSlot(IAugmentable tile, IInventory inventory,
                                         int slotIndex, int x, int y,
                                         CallbackInfo callbackInfo) {
        arcaneCore$myTile = tile;
        arcaneCore$slotIndex = slotIndex;
    }

    @Unique
    private boolean arcaneCore$isStale() {
        return arcaneCore$myTile == null
                || arcaneCore$slotIndex < 0
                || arcaneCore$slotIndex >= arcaneCore$myTile.getAugmentSlots().length;
    }

    @Inject(method = "getStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$guardStaleSlotRead(CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (arcaneCore$isStale()) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$rejectStaleSlotInsert(ItemStack stack,
                                                   CallbackInfoReturnable<Boolean> callbackInfo) {
        if (arcaneCore$isStale()) {
            callbackInfo.setReturnValue(Boolean.FALSE);
        }
    }

    @Inject(method = "putStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$ignoreStaleSlotWrite(ItemStack stack, CallbackInfo callbackInfo) {
        if (arcaneCore$isStale()) {
            callbackInfo.cancel();
        }
    }

    @Inject(method = "decrStackSize", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$ignoreStaleSlotRemoval(int amount,
                                                    CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (arcaneCore$isStale()) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "decrStackSize", at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshLevelAfterRemoval(int amount,
                                                      CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (!arcaneCore$isStale() && arcaneCore$myTile instanceof TileAugmentableSecure) {
            arcaneCore$myTile.updateAugmentStatus();
            if (arcaneCore$myTile instanceof TileEntity) {
                ((TileEntity) arcaneCore$myTile).markDirty();
            }
        }
    }
}
