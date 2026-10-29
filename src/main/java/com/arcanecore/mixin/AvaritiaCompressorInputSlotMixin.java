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
 * Client-side Slot support for the compressor's oversized input.
 *
 * <p>This is deliberately kept in the client mixin list. The server does not
 * need it, and applying it while Slot itself is being loaded can recurse into
 * the compressor's inventory class.</p>
 */
@Pseudo
@Mixin(targets = "morph.avaritia.container.ContainerNeutroniumCompressor", remap = false)
public abstract class AvaritiaCompressorInputSlotMixin {

    @Inject(method = "<init>", at = @At("RETURN"), require = 1, remap = false)
    private void arcaneCore$replaceInputSlot(
            net.minecraft.entity.player.InventoryPlayer inventory,
            morph.avaritia.tile.TileNeutroniumCompressor compressor,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
        net.minecraft.inventory.Container container =
                (net.minecraft.inventory.Container) (Object) this;
        if (container.inventorySlots == null || container.inventorySlots.size() <= 1) {
            return;
        }
        Slot input = container.inventorySlots.get(0);
        // Remove Avaritia's original 64-item Slot and reinsert our replacement
        // in the same position. This preserves slot indices for the machine
        // inventory and avoids a global Slot mixin.
        container.inventorySlots.remove(0);
        container.inventorySlots.add(0, AvaritiaCompressorCompat.oversizedInputSlot(
                input.inventory, 0, input.xPos, input.yPos));
    }

    @Inject(method = "func_184996_a", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$handleOversizedInputClick(
            int slotId, int mouseButton,
            net.minecraft.inventory.ClickType clickType,
            net.minecraft.entity.player.EntityPlayer player,
            CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (mouseButton != 0 || clickType != net.minecraft.inventory.ClickType.PICKUP
                || slotId != 0) {
            return;
        }
        net.minecraft.inventory.Container container =
                (net.minecraft.inventory.Container) (Object) this;
        ItemStack held = player.inventory.getItemStack();
        if (held.isEmpty()) {
            return;
        }
        if (AvaritiaCompressorCompat.mergeHeldIntoOversizedInput(
                container, player, slotId)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
            return;
        }
        Slot target = container.inventorySlots.get(0);
        if (!target.isItemValid(held)) {
            return;
        }
        ItemStack existing = target.getStack();
        if (existing.isEmpty()) {
            target.putStack(held.copy());
            held.setCount(0);
        } else if (ItemStack.areItemsEqual(existing, held)
                && ItemStack.areItemStackTagsEqual(existing, held)
                && existing.getCount() < AvaritiaCompressorCompat.MAX_SLOT_COUNT) {
            int accepted = Math.min(held.getCount(),
                    AvaritiaCompressorCompat.MAX_SLOT_COUNT - existing.getCount());
            existing.grow(accepted);
            held.shrink(accepted);
            target.onSlotChanged();
        } else {
            return;
        }
        player.inventory.setItemStack(held);
        container.detectAndSendChanges();
        callbackInfo.setReturnValue(ItemStack.EMPTY);
    }
}
