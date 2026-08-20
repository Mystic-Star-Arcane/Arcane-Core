package com.arcanecore.mixin;

import com.arcanecore.thermal.ParallelAugmentLogic;
import com.arcanecore.thermal.ReceptionCoilLogic;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.thermalexpansion.block.machine.TileMachineBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Validates custom augments at every Thermal installation entry point. */
@Mixin(value = TileAugmentableSecure.class, remap = false)
public abstract class TileAugmentableSecureMixin {
    @Inject(
            method = "isValidAugment(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false
    )
    private void arcaneCore$acceptCustomAugment(ItemStack augment,
                                                 CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)) {
            return;
        }
        IAugmentable tile = (IAugmentable) this;
        if (ReceptionCoilLogic.isCoil(augment)) {
            callbackInfo.setReturnValue(ReceptionCoilLogic.canInstall(
                    tile, ReceptionCoilLogic.getTier(augment)));
        } else if (ParallelAugmentLogic.isParallel(augment)) {
            callbackInfo.setReturnValue(ParallelAugmentLogic.canInstall(
                    tile, ParallelAugmentLogic.getTier(augment)));
        }
    }

    @Inject(
            method = "installAugment(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false
    )
    private void arcaneCore$rejectSecondParallel(ItemStack augment,
                                                 CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)
                || !ParallelAugmentLogic.isParallel(augment)) {
            return;
        }
        IAugmentable tile = (IAugmentable) this;
        if (!ParallelAugmentLogic.canInstall(tile,
                ParallelAugmentLogic.getTier(augment))) {
            callbackInfo.setReturnValue(Boolean.FALSE);
        }
    }

    @Inject(method = "installAugmentToSlot", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$validateCustomAugmentSlot(int slot,
                                                       CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)) {
            return;
        }
        IAugmentable tile = (IAugmentable) this;
        ItemStack[] slots = tile.getAugmentSlots();
        if (slot < 0 || slot >= slots.length) {
            return;
        }
        if (ParallelAugmentLogic.isParallel(slots[slot])) {
            callbackInfo.setReturnValue(ParallelAugmentLogic.isAllowedParallelSlot(tile, slot));
        } else if (ReceptionCoilLogic.isCoil(slots[slot])) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "updateAugmentStatus", at = @At("HEAD"), remap = false)
    private void arcaneCore$removeDuplicateParallel(CallbackInfo callbackInfo) {
        if ((Object) this instanceof TileMachineBase) {
            IAugmentable tile = (IAugmentable) (Object) this;
            arcaneCore$augmentSnapshot = arcaneCore$copyAugments(tile);
            ParallelAugmentLogic.removeExtraParallelAugments(tile);
        }
    }

    @Inject(method = "updateAugmentStatus", at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshReceptionCoilStorage(CallbackInfo callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)) {
            return;
        }
        IAugmentable tile = (IAugmentable) (Object) this;
        ItemStack[] current = arcaneCore$copyAugments(tile);
        if (!arcaneCore$sameAugments(arcaneCore$augmentSnapshot, current)) {
            ReceptionCoilLogic.refreshEnergyStorage(tile);
        }
        arcaneCore$augmentSnapshot = null;
    }

    @Unique
    private ItemStack[] arcaneCore$augmentSnapshot;

    @Unique
    private static ItemStack[] arcaneCore$copyAugments(IAugmentable tile) {
        ItemStack[] source = tile.getAugmentSlots();
        ItemStack[] copy = new ItemStack[source.length];
        for (int index = 0; index < source.length; index++) {
            copy[index] = source[index].isEmpty() ? ItemStack.EMPTY : source[index].copy();
        }
        return copy;
    }

    @Unique
    private static boolean arcaneCore$sameAugments(ItemStack[] first, ItemStack[] second) {
        if (first == null || second == null || first.length != second.length) {
            return false;
        }
        for (int index = 0; index < first.length; index++) {
            ItemStack left = first[index];
            ItemStack right = second[index];
            if (left.isEmpty() && right.isEmpty()) {
                continue;
            }
            if (left.isEmpty() != right.isEmpty()
                    || !left.isItemEqual(right)
                    || !ItemStack.areItemStackTagsEqual(left, right)
                    || left.getCount() != right.getCount()) {
                return false;
            }
        }
        return true;
    }
}
