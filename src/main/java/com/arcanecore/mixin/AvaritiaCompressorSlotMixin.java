package com.arcanecore.mixin;

import com.arcanecore.compat.avaritia.AvaritiaCompressorCompat;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Supports moving an oversized input stack into Avaritia's compressor with a
 * normal left click or shift-click. Vanilla's generic Slot path caps insertion
 * at ItemStack#getMaxStackSize even when the slot reports a larger limit.
 */
@Pseudo
@Mixin(targets = "morph.avaritia.container.ContainerNeutroniumCompressor", remap = false)
public abstract class AvaritiaCompressorSlotMixin {

    @Inject(method = "func_82846_b", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$transferWholeOversizedStack(
            net.minecraft.entity.player.EntityPlayer player, int slotNumber,
            CallbackInfoReturnable<ItemStack> callbackInfo) {
        net.minecraft.inventory.Container container =
                (net.minecraft.inventory.Container) (Object) this;
        if (AvaritiaCompressorCompat.moveWholeStackIntoInput(container, slotNumber)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (slotNumber <= 0 || slotNumber >= container.inventorySlots.size()) {
            return;
        }

        Slot source = container.inventorySlots.get(slotNumber);
        Slot target = container.inventorySlots.get(0);
        if (source == null || target == null || !source.getHasStack()
                || !target.isItemValid(source.getStack())) {
            return;
        }

        ItemStack moving = source.getStack();
        if (moving.getCount() <= moving.getMaxStackSize()) {
            return;
        }
        ItemStack existing = target.getStack();
        if (existing.isEmpty()) {
            target.putStack(moving.copy());
            source.putStack(ItemStack.EMPTY);
            callbackInfo.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (ItemStack.areItemsEqual(existing, moving)
                && ItemStack.areItemStackTagsEqual(existing, moving)
                && existing.getCount() < AvaritiaCompressorCompat.MAX_SLOT_COUNT) {
            int accepted = Math.min(moving.getCount(),
                    AvaritiaCompressorCompat.MAX_SLOT_COUNT - existing.getCount());
            existing.grow(accepted);
            moving.shrink(accepted);
            target.onSlotChanged();
            if (moving.isEmpty()) {
                source.putStack(ItemStack.EMPTY);
            } else {
                source.onSlotChanged();
            }
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }
}
