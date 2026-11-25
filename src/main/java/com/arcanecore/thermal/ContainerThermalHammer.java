package com.arcanecore.thermal;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;

/** Double-chest layout with a 3x3 ghost-input selector and normal player inventory. */
public final class ContainerThermalHammer extends Container {
    private final EntityPlayer player;
    private final InventoryBasic ghostInventory =
            new InventoryBasic("arcane_core.thermal_hammer", false, 9);

    public ContainerThermalHammer(EntityPlayer player) {
        this.player = player;
        setMarkedItem(player.world.isRemote
                ? ItemStack.EMPTY
                : ThermalHammerCompression.getMarkedItem(player));

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                addSlotToContainer(new GhostSlot(ghostInventory, row * 3 + column,
                        62 + column * 18, 54 + row * 18));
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

    public void setMarkedItem(ItemStack stack) {
        ItemStack display = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        if (!display.isEmpty()) {
            display.setCount(1);
        }
        for (int i = 0; i < ghostInventory.getSizeInventory(); i++) {
            ghostInventory.setInventorySlotContents(i, display.isEmpty()
                    ? ItemStack.EMPTY : display.copy());
        }
        ghostInventory.markDirty();
    }

    @Override
    public ItemStack slotClick(int slotId, int dragType, ClickType clickType, EntityPlayer clicker) {
        if (slotId >= 0 && slotId < 9) {
            if (clickType == ClickType.PICKUP) {
                ItemStack carried = clicker.inventory.getItemStack();
                ItemStack marked = carried.isEmpty() ? ItemStack.EMPTY : carried.copy();
                setMarkedItem(marked);
                if (!clicker.world.isRemote) {
                    ThermalHammerCompression.setMarkedItem(clicker, marked);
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
