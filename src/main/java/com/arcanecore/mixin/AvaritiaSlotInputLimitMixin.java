package com.arcanecore.mixin;

import com.arcanecore.compat.avaritia.AvaritiaCompressorCompat;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Widens only the compressor's input Slot from 64 to the signed-int limit. */
@Mixin(value = Slot.class, remap = false)
public abstract class AvaritiaSlotInputLimitMixin {
    @Shadow
    public IInventory inventory;

    @Inject(method = "getSlotStackLimit", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$allowOversizedCompressorInput(
            CallbackInfoReturnable<Integer> callbackInfo) {
        if (AvaritiaCompressorCompat.isCompressorInput(this.inventory, (Slot) (Object) this)) {
            callbackInfo.setReturnValue(AvaritiaCompressorCompat.MAX_SLOT_COUNT);
        }
    }

    @Inject(method = "getItemStackLimit", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$allowOversizedCompressorInputStack(
            ItemStack stack, CallbackInfoReturnable<Integer> callbackInfo) {
        if (AvaritiaCompressorCompat.isCompressorInput(this.inventory, (Slot) (Object) this)) {
            callbackInfo.setReturnValue(AvaritiaCompressorCompat.MAX_SLOT_COUNT);
        }
    }
}
