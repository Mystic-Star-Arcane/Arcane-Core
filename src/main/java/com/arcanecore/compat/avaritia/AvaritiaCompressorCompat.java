package com.arcanecore.compat.avaritia;

import morph.avaritia.recipe.AvaritiaRecipeManager;
import morph.avaritia.recipe.compressor.ICompressorRecipe;
import morph.avaritia.tile.TileNeutroniumCompressor;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * Shared rules for Avaritia's neutronium compressor.
 *
 * <p>The machine has one logical input slot. Avaritia normally consumes one
 * item per tick. Arcane Core instead treats a complete recipe as one atomic
 * operation: nothing is consumed until the whole cost is present.</p>
 */
public final class AvaritiaCompressorCompat {
    public static final int MAX_SLOT_COUNT = Integer.MAX_VALUE;
    public static final int INPUT_SLOT = 0;

    private AvaritiaCompressorCompat() {
    }

    public static boolean isCompressorInput(Object inventory, Slot slot) {
        return inventory instanceof TileNeutroniumCompressor
                && slot != null
                && slot.getSlotIndex() == INPUT_SLOT;
    }

    /**
     * Avaritia's compressor inventory is private, so the optional container
     * hook uses a dedicated Slot subclass rather than changing vanilla Slot
     * globally. This keeps the oversized limit scoped to the compressor.
     */
    public static Slot oversizedInputSlot(
            net.minecraft.inventory.IInventory inventory, int index,
            int x, int y) {
        return new OversizedInputSlot(inventory, index, x, y);
    }

    /** Places a whole held stack into the dedicated input slot. */
    public static boolean mergeHeldIntoOversizedInput(
            net.minecraft.inventory.Container container,
            net.minecraft.entity.player.EntityPlayer player, int sourceSlot) {
        if (container == null || player == null
                || sourceSlot < 0 || sourceSlot >= container.inventorySlots.size()) {
            return false;
        }
        ItemStack held = player.inventory.getItemStack();
        if (held == null || held.isEmpty()) {
            return false;
        }
        Slot target = container.inventorySlots.get(INPUT_SLOT);
        if (target == null || !target.isItemValid(held)) {
            return false;
        }

        ItemStack existing = target.getStack();
        if (existing.isEmpty()) {
            target.putStack(held.copy());
            held.setCount(0);
            player.inventory.setItemStack(ItemStack.EMPTY);
        } else if (ItemStack.areItemsEqual(existing, held)
                && ItemStack.areItemStackTagsEqual(existing, held)) {
            int accepted = Math.min(held.getCount(),
                    MAX_SLOT_COUNT - existing.getCount());
            if (accepted <= 0) {
                return false;
            }
            existing.grow(accepted);
            held.shrink(accepted);
            target.onSlotChanged();
            player.inventory.setItemStack(held);
        } else {
            return false;
        }
        container.detectAndSendChanges();
        return true;
    }

    /** Moves an entire oversized source stack into the dedicated input. */
    public static boolean moveWholeStackIntoInput(
            net.minecraft.inventory.Container container, int sourceSlot) {
        if (container == null || sourceSlot <= INPUT_SLOT
                || sourceSlot >= container.inventorySlots.size()) {
            return false;
        }
        Slot source = container.inventorySlots.get(sourceSlot);
        Slot target = container.inventorySlots.get(INPUT_SLOT);
        if (source == null || target == null || !source.getHasStack()
                || !target.isItemValid(source.getStack())) {
            return false;
        }
        ItemStack moving = source.getStack();
        if (moving.getCount() <= moving.getMaxStackSize()) {
            return false;
        }
        ItemStack existing = target.getStack();
        if (existing.isEmpty()) {
            target.putStack(moving.copy());
            source.putStack(ItemStack.EMPTY);
            container.detectAndSendChanges();
            return true;
        }
        if (!ItemStack.areItemsEqual(existing, moving)
                || !ItemStack.areItemStackTagsEqual(existing, moving)) {
            return false;
        }
        int accepted = Math.min(moving.getCount(),
                MAX_SLOT_COUNT - existing.getCount());
        if (accepted <= 0) {
            return false;
        }
        existing.grow(accepted);
        moving.shrink(accepted);
        target.onSlotChanged();
        if (moving.isEmpty()) {
            source.putStack(ItemStack.EMPTY);
        } else {
            source.onSlotChanged();
        }
        container.detectAndSendChanges();
        return true;
    }

    public static ICompressorRecipe recipeFor(ItemStack input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        ICompressorRecipe recipe = AvaritiaRecipeManager.getCompressorRecipeFromInput(input);
        if (recipe == null || recipe.getCost() <= 0) {
            return null;
        }
        return recipe;
    }

    public static int completeBatches(ItemStack input, ItemStack output,
                                      ICompressorRecipe recipe) {
        if (input == null || input.isEmpty() || recipe == null) {
            return 0;
        }
        int cost = recipe.getCost();
        if (cost <= 0 || input.getCount() < cost) {
            return 0;
        }

        ItemStack result = recipe.getResult();
        if (result == null || result.isEmpty()) {
            return 0;
        }
        int availableOutput = Math.min(MAX_SLOT_COUNT,
                Math.max(1, result.getMaxStackSize()));
        if (output != null && !output.isEmpty()) {
            if (output.getItem() != result.getItem()
                    || output.getItemDamage() != result.getItemDamage()
                    || output.getCount() >= availableOutput) {
                return 0;
            }
            availableOutput -= output.getCount();
        }
        return Math.min(input.getCount() / cost, availableOutput);
    }

    public static boolean canCompress(ItemStack input, ItemStack output) {
        ICompressorRecipe recipe = recipeFor(input);
        return recipe != null && completeBatches(input, output, recipe) > 0;
    }

    /**
     * Removes the exact input cost for every result produced and returns the
     * number of completed recipes (zero when nothing changed).
     */
    public static int compressBatches(TileNeutroniumCompressor compressor,
                                      ItemStack input, ItemStack output) {
        ICompressorRecipe recipe = recipeFor(input);
        int batches = completeBatches(input, output, recipe);
        if (batches <= 0) {
            return 0;
        }

        ItemStack result = recipe.getResult();
        if (output == null || output.isEmpty()) {
            ItemStack created = result.copy();
            created.setCount(batches);
            compressor.func_70299_a(1, created);
        } else {
            output.grow(batches);
            compressor.func_70299_a(1, output);
        }

        long consumed = (long) batches * recipe.getCost();
        if (input.getCount() <= consumed) {
            compressor.func_70299_a(0, ItemStack.EMPTY);
        } else {
            input.shrink((int) consumed);
            compressor.func_70299_a(0, input);
        }
        return batches;
    }

    private static final class OversizedInputSlot extends Slot {
        private OversizedInputSlot(net.minecraft.inventory.IInventory inventory,
                                   int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public int getSlotStackLimit() {
            return MAX_SLOT_COUNT;
        }

        @Override
        public int getItemStackLimit(ItemStack stack) {
            return MAX_SLOT_COUNT;
        }
    }
}
