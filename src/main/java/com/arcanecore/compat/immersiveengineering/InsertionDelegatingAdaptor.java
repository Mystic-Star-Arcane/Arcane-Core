package com.arcanecore.compat.immersiveengineering;

import appeng.api.config.FuzzyMode;
import appeng.util.InventoryAdaptor;
import appeng.util.inv.IInventoryDestination;
import appeng.util.inv.ItemSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Collections;
import java.util.Iterator;

/** Routes only insertion to the multiblock; extraction still uses the contacted port. */
public final class InsertionDelegatingAdaptor extends InventoryAdaptor {
    private final IItemHandler inputs;
    private final InventoryAdaptor original;

    public InsertionDelegatingAdaptor(IItemHandler inputs, InventoryAdaptor original) {
        this.inputs = inputs;
        this.original = original;
    }

    @Override
    public ItemStack addItems(ItemStack stack) {
        return ItemHandlerHelper.insertItem(inputs, stack.copy(), false);
    }

    @Override
    public ItemStack simulateAdd(ItemStack stack) {
        return ItemHandlerHelper.insertItem(inputs, stack.copy(), true);
    }

    @Override
    public boolean hasSlots() {
        return inputs.getSlots() > 0;
    }

    @Override
    public boolean containsItems() {
        for (int slot = 0; slot < inputs.getSlots(); slot++) {
            if (!inputs.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack removeItems(int amount, ItemStack filter, IInventoryDestination destination) {
        return original == null ? ItemStack.EMPTY : original.removeItems(amount, filter, destination);
    }

    @Override
    public ItemStack simulateRemove(int amount, ItemStack filter, IInventoryDestination destination) {
        return original == null ? ItemStack.EMPTY : original.simulateRemove(amount, filter, destination);
    }

    @Override
    public ItemStack removeSimilarItems(int amount, ItemStack filter, FuzzyMode mode,
                                       IInventoryDestination destination) {
        return original == null ? ItemStack.EMPTY
                : original.removeSimilarItems(amount, filter, mode, destination);
    }

    @Override
    public ItemStack simulateSimilarRemove(int amount, ItemStack filter, FuzzyMode mode,
                                          IInventoryDestination destination) {
        return original == null ? ItemStack.EMPTY
                : original.simulateSimilarRemove(amount, filter, mode, destination);
    }

    @Override
    public Iterator<ItemSlot> iterator() {
        // Storage buses may enumerate the original output, never the new remote input.
        return original == null ? Collections.<ItemSlot>emptyList().iterator() : original.iterator();
    }
}
