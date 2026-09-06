package com.arcanecore.thermal;

/**
 * Access to the persistent base level used by the slot-managed Thermal
 * upgrade system. The interface is added to Thermal tiles by a mixin so the
 * installation path can establish the base level before changing the tile's
 * level for the first time.
 */
public interface IArcaneUpgradeState {
    void arcaneCore$initializeUpgradeState(int baseLevel, boolean creative);
}
