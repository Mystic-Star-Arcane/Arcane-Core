package blusunrize.immersiveengineering.common.blocks.stone;

import blusunrize.immersiveengineering.common.blocks.TileEntityMultiblockPart;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/** Deliberately permissive slot validation, as in the original GUI-only inventory. */
public final class TileEntityBlastFurnace extends TileEntityMultiblockPart {
    private final NonNullList<ItemStack> inventory = NonNullList.withSize(4, ItemStack.EMPTY);

    public NonNullList<ItemStack> getInventory() {
        return inventory;
    }

    public boolean isStackValid(int slot, ItemStack stack) {
        return true;
    }

    public int getSlotLimit(int slot) {
        return 64;
    }
}
