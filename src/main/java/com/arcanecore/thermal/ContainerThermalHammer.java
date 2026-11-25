package com.arcanecore.thermal;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;

/** Double-chest layout with 54 independent ghost-input slots and player inventory. */
public final class ContainerThermalHammer extends Container {
    private final InventoryBasic ghostInventory =
            new InventoryBasic("arcane_core.thermal_hammer", false, 54);

    public ContainerThermalHammer(EntityPlayer player) {
        for (int row = 0; row < 6; row++) {
            for (int column = 0; column < 9; column++) {
                int index = row * 9 + column;
                addSlotToContainer(new GhostSlot(ghostInventory, index,
                        8 + column * 18, 18 + row * 18));
                if (!player.world.isRemote) {
                    ghostInventory.setInventorySlotContents(index,
                            ThermalHammerCompression.getMarkedItem(player, index));
                }
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int inventoryIndex = column + row * 9 + 9;
                addSlotToContainer(new Slot(player.inventory, inventoryIndex,
                        8 + column * 18, 140 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlotToContainer(new Slot(player.inventory, column,
                    8 + column * 18, 198));
        }
    }

    public void setMarkedItem(int index, ItemStack stack) {
        if (index < 0 || index >= ghostInventory.getSizeInventory()) {
            return;
        }
        ItemStack display = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        if (!display.isEmpty()) {
            display.setCount(1);
        }
        ghostInventory.setInventorySlotContents(index, display);
        ghostInventory.markDirty();
    }

    @Override
    public ItemStack slotClick(int slotId, int dragType, ClickType clickType, EntityPlayer clicker) {
        if (slotId >= 0 && slotId < 54) {
            if (clickType == ClickType.PICKUP) {
                ItemStack carried = clicker.inventory.getItemStack();
                ItemStack marked = carried.isEmpty() ? ItemStack.EMPTY : carried.copy();
                setMarkedItem(slotId, marked);
                if (!clicker.world.isRemote) {
                    ThermalHammerCompression.setMarkedItem(clicker, slotId, marked);
                }
            }
            return ItemStack.EMPTY;
        }
        return super.slotClick(slotId, dragType, clickType, clicker);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canInteractWith(EntityPlayer playerIn) {
        return true;
    }

    private static final class GhostSlot extends Slot {
        private GhostSlot(IInventory inventory, int index, int xPosition, int yPosition) {
            super(inventory, index, xPosition, yPosition);
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return false;
        }

        @Override
        public boolean canTakeStack(EntityPlayer player) {
            return false;
        }

        @Override
        public int getItemStackLimit(ItemStack stack) {
            return 1;
        }
    }
}
