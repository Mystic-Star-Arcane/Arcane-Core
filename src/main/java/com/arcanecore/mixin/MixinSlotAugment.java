package com.arcanecore.mixin;

import cofh.api.core.IAugmentable;
import cofh.core.gui.slot.SlotAugment;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Allows Thermal augment slots to retain and remove stacked augments. */
@Mixin(value = SlotAugment.class, remap = false)
public abstract class MixinSlotAugment extends Slot {
    @Shadow(remap = false)
    IAugmentable myTile;

    public MixinSlotAugment(IInventory inventoryIn, int index, int xPosition, int yPosition) {
        super(inventoryIn, index, xPosition, yPosition);
    }

    @Override
    public int getSlotStackLimit() {
        return 64;
    }

    @Override
    public ItemStack decrStackSize(int amount) {
        ItemStack[] slots = myTile.getAugmentSlots();
        int index = getSlotIndex();
        if (index < 0 || index >= slots.length || slots[index].isEmpty()) {
            return ItemStack.EMPTY;
        }
        return slots[index].splitStack(amount);
    }
}
