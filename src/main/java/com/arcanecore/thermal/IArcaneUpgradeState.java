package com.arcanecore.thermal;

import net.minecraft.item.ItemStack;

/**
 * Access to the persistent base level used by the slot-managed Thermal
 * upgrade system. The interface is added to Thermal tiles by a mixin so the
 * installation path can establish the base level before changing the tile's
 * level for the first time.
 */
public interface IArcaneUpgradeState {
    void arcaneCore$initializeUpgradeState(int baseLevel, boolean creative);

    /** Captures a legacy machine's base before a GUI kit is removed. */
    void arcaneCore$initializeUpgradeStateFromRemoval(ItemStack removed);
}
