package com.arcanecore.mixin;

import com.arcanecore.compat.avaritia.AvaritiaCompressorCompat;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.ClickType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
            CallbackInfo callbackInfo) {
        net.minecraft.inventory.Container container =
                (net.minecraft.inventory.Container) (Object) this;
        if (container.inventorySlots == null || container.inventorySlots.size() <= 1) {
            return;
        }
        Slot original = container.inventorySlots.get(0);
        if (original == null || original.getSlotIndex() != 0) {
            return;
        }
        /* Original input is machine slot 0 at (39,35). Do not touch the
           scrolling preview at slot 3 or the output slot at slot 1. */
        container.inventorySlots.remove(0);
        container.inventorySlots.add(0, AvaritiaCompressorCompat.oversizedInputSlot(
                original.inventory, 0, 39, 35));
        for (int i = 0; i < container.inventorySlots.size(); i++) {
            container.inventorySlots.get(i).slotNumber = i;
        }
    }

    /**
     * Container#slotClick has its own 64-item merge branch. It never reaches
     * our Slot#putStack override when the cursor already holds the item, so
     * handle only a plain PICKUP on the real input slot here.
     */
    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("HEAD"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$clickOversizedInput(
            int slotId, int dragType, ClickType clickType, EntityPlayer player,
            CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (slotId != AvaritiaCompressorCompat.INPUT_SLOT
                || player == null || clickType != ClickType.PICKUP
                || dragType < 0 || dragType > 1) {
            return;
        }
        net.minecraft.inventory.Container container =
                (net.minecraft.inventory.Container) (Object) this;
        if (AvaritiaCompressorCompat.handleInputPickup(
                container, player, dragType == 1)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }
}
