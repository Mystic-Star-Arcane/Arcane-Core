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

    /**
     * Avaritia creates its input with {@code new Slot(machine, 0, 39, 35)}.
     * Replace that construction directly, so the original Slot is never
     * created and the replacement is still registered through
     * Container#addSlotToContainer with the original coordinates and number.
     */
    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "<init>",
            at = @At(
                    value = "NEW",
                    target = "net/minecraft/inventory/Slot"),
            require = 1,
            remap = false)
    private Slot arcaneCore$createOversizedInputSlot(
            net.minecraft.inventory.IInventory inventory, int index, int x, int y) {
        return AvaritiaCompressorCompat.oversizedInputSlot(
                inventory, index, x, y);
    }

    @Inject(method = "func_184996_a", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$handleOversizedInputClick(
            int slotId, int mouseButton,
            net.minecraft.inventory.ClickType clickType,
            net.minecraft.entity.player.EntityPlayer player,
            CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (clickType != net.minecraft.inventory.ClickType.PICKUP
                || slotId != 0 || player == null) {
            return;
        }
        net.minecraft.inventory.Container container =
                (net.minecraft.inventory.Container) (Object) this;
        ItemStack held = player.inventory.getItemStack();
        if (!held.isEmpty()) {
            if (mouseButton == 0 && AvaritiaCompressorCompat.mergeHeldIntoOversizedInput(
                    container, player, slotId)) {
                callbackInfo.setReturnValue(ItemStack.EMPTY);
            }
            return;
        }
        if (mouseButton != 0) {
            return;
        }
        Slot target = container.inventorySlots.get(0);
        ItemStack source = target.getStack();
        if (source.isEmpty()) {
            return;
        }
        player.inventory.setItemStack(source.copy());
        target.putStack(ItemStack.EMPTY);
        container.detectAndSendChanges();
        callbackInfo.setReturnValue(source.copy());
    }
}
