package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeContainerTracker;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import com.arcanecore.thermal.IArcaneUpgradeState;
import cofh.api.core.IAugmentable;
import cofh.api.tileentity.IUpgradeable;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.gui.slot.SlotAugment;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guards old SlotAugment instances after a machine's original augment array shrinks. */
@Mixin(value = SlotAugment.class, remap = false)
public abstract class ThermalUpgradeSlotMixin {
    @Unique
    private IAugmentable arcaneCore$myTile;

    @Unique
    private int arcaneCore$slotIndex = -1;

    @Unique
    private ItemStack arcaneCore$lastStack = ItemStack.EMPTY;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void arcaneCore$captureSlot(IAugmentable tile, IInventory inventory,
                                         int slotIndex, int x, int y,
                                         CallbackInfo callbackInfo) {
        arcaneCore$myTile = tile;
        arcaneCore$slotIndex = slotIndex;
        arcaneCore$lastStack = arcaneCore$currentStack().copy();
        ThermalUpgradeContainerTracker.register((Slot) (Object) this, tile);
    }

    /**
     * Capture the machine level before SlotAugment writes the first Thermal
     * upgrade into the array.  A conversion kit can jump several levels, so
     * inferring the base after the write would lose the real pre-upgrade tier.
     */
    @Inject(method = {"putStack", "func_75215_d"}, at = @At("HEAD"), remap = false)
    private void arcaneCore$captureBaseBeforeUpgradeWrite(ItemStack stack,
                                                            CallbackInfo callbackInfo) {
        if (arcaneCore$myTile == null
                || arcaneCore$isClientSlot()
                || !(arcaneCore$myTile instanceof IArcaneUpgradeState)
                || !(arcaneCore$myTile instanceof IUpgradeable)
                || !(arcaneCore$myTile instanceof TileAugmentableSecure)
                || !ThermalUpgradeSlotLogic.isUpgrade(stack)) {
            return;
        }
        IArcaneUpgradeState state = (IArcaneUpgradeState) arcaneCore$myTile;
        state.arcaneCore$initializeUpgradeState(
                ((IUpgradeable) arcaneCore$myTile).getLevel(),
                ((TileAugmentableSecure) arcaneCore$myTile).isCreative);
    }

    @Unique
    private ItemStack arcaneCore$currentStack() {
        if (arcaneCore$myTile == null || arcaneCore$slotIndex < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack[] slots = arcaneCore$myTile.getAugmentSlots();
        if (slots == null || arcaneCore$slotIndex >= slots.length || slots[arcaneCore$slotIndex] == null) {
            return ItemStack.EMPTY;
        }
        return slots[arcaneCore$slotIndex];
    }

    @Unique
    private void arcaneCore$captureLegacyBaseBeforeRemoval(ItemStack removed) {
        if (!arcaneCore$isClientSlot() && arcaneCore$myTile instanceof IArcaneUpgradeState
                && ThermalUpgradeSlotLogic.isUpgrade(removed)) {
            ((IArcaneUpgradeState) arcaneCore$myTile)
                    .arcaneCore$initializeUpgradeStateFromRemoval(removed);
        }
    }

    @Unique
    private boolean arcaneCore$isClientSlot() {
        if (!(arcaneCore$myTile instanceof TileEntity)) {
            return false;
        }
        TileEntity tile = (TileEntity) arcaneCore$myTile;
        return tile.getWorld() != null && tile.getWorld().isRemote;
    }

    @Unique
    private boolean arcaneCore$isStale() {
        ItemStack[] slots = arcaneCore$myTile == null
                ? null : arcaneCore$myTile.getAugmentSlots();
        return arcaneCore$myTile == null
                || arcaneCore$slotIndex < 0
                || slots == null
                || arcaneCore$slotIndex >= slots.length;
    }

    @Unique
    private boolean arcaneCore$isOutsideLogicalSlots() {
        return arcaneCore$isStale()
                || arcaneCore$slotIndex >= ThermalUpgradeSlotLogic.getLogicalSlotCount(arcaneCore$myTile);
    }

    @Unique
    private boolean arcaneCore$isValidTargetSlot(ItemStack stack) {
        if (arcaneCore$myTile == null || stack == null || stack.isEmpty()) {
            return false;
        }
        // The slot itself must be within the configured slot count. The
        // upgrade's level is validated by TileAugmentableSecure against the
        // machine's current level; it must not be compared with the slot
        // index. For example, a level-2 kit is valid in any empty slot of a
        // level-2 machine, including slots 3..4 when those slots exist.
        return !arcaneCore$isStale()
                && !arcaneCore$isOutsideLogicalSlots()
                && arcaneCore$myTile.isValidAugment(stack);
    }

    @Inject(method = {"getStack", "func_75211_c"}, at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$guardStaleSlotRead(CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (arcaneCore$isStale() || arcaneCore$isOutsideLogicalSlots()) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = {"isItemValid", "func_75214_a"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$rejectStaleSlotInsert(ItemStack stack,
                                                   CallbackInfoReturnable<Boolean> callbackInfo) {
        if (arcaneCore$isStale() || arcaneCore$isOutsideLogicalSlots()) {
            callbackInfo.setReturnValue(Boolean.FALSE);
            return;
        }
        if (ThermalUpgradeSlotLogic.isUpgrade(stack)
                && ThermalUpgradeSlotLogic.isSupported(arcaneCore$myTile)) {
            // Any tier can occupy any valid empty slot; duplicate tiers are
            // rejected centrally by canInstallUpgradeInSlot.
            callbackInfo.setReturnValue(ThermalUpgradeSlotLogic.canInstallUpgradeInSlot(
                    arcaneCore$myTile, arcaneCore$slotIndex, stack));
        }
    }

    @Inject(method = {"putStack", "func_75215_d"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$ignoreStaleSlotWrite(ItemStack stack, CallbackInfo callbackInfo) {
        if (arcaneCore$isStale() || arcaneCore$isOutsideLogicalSlots()) {
            callbackInfo.cancel();
            return;
        }
        // CoFH's container sync writes the authoritative augment array through
        // Slot.putStack. That is not a fresh install: the kit already changes
        // the machine level, so canInstallUpgrade would reject it as a duplicate.
        // Only accept the packet copy on the client; the server still validates
        // all player-driven slot clicks in isItemValid.
        if (arcaneCore$isClientSlot()) {
            return;
        }
        if (ThermalUpgradeSlotLogic.isUpgrade(stack)
                && !ThermalUpgradeSlotLogic.canInstallUpgradeInSlot(
                arcaneCore$myTile, arcaneCore$slotIndex, stack)) {
            callbackInfo.cancel();
        }
    }

    @Inject(method = {"decrStackSize", "func_75209_a"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$ignoreStaleSlotRemoval(int amount,
                                                    CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (arcaneCore$isStale() || arcaneCore$isOutsideLogicalSlots()) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }

    /** Capture the old stack before SlotAugment removes it from the array. */
    @Inject(method = {"decrStackSize", "func_75209_a"}, at = @At("HEAD"), remap = false)
    private void arcaneCore$captureBaseBeforeDirectRemoval(
            int amount, CallbackInfoReturnable<ItemStack> callbackInfo) {
        arcaneCore$captureLegacyBaseBeforeRemoval(arcaneCore$currentStack());
    }

    /**
     * Observe a removal before SlotAugment invokes updateAugmentStatus().
     * That update may already lower the machine level, which otherwise makes
     * it impossible to identify the first removed kit and cascade-remove all
     * dependent higher tiers reliably.
     */
    @Inject(method = {"onSlotChanged", "func_75218_e"}, at = @At("HEAD"), remap = false)
    private void arcaneCore$observeRemovalBeforeThermalRecalculation(
            CallbackInfo callbackInfo) {
        ItemStack current = arcaneCore$currentStack();
        if (ThermalUpgradeSlotLogic.isUpgrade(arcaneCore$lastStack)
                && (current == null || current.isEmpty())) {
            arcaneCore$captureLegacyBaseBeforeRemoval(arcaneCore$lastStack);
            ThermalUpgradeMutationCoordinator.observeSlotMutation(
                    arcaneCore$myTile,
                    ThermalUpgradeSlotLogic.getUpgradeLevel(arcaneCore$lastStack));
        }
    }

    @Inject(method = {"decrStackSize", "func_75209_a"}, at = @At("RETURN"), remap = false)
    private void arcaneCore$observeRemoval(int amount,
                                            CallbackInfoReturnable<ItemStack> callbackInfo) {
        ItemStack removed = callbackInfo.getReturnValue();
        if (removed != null && ThermalUpgradeSlotLogic.isUpgrade(removed)
                && arcaneCore$myTile != null) {
            ThermalUpgradeMutationCoordinator.observeSlotMutation(
                    arcaneCore$myTile, ThermalUpgradeSlotLogic.getUpgradeLevel(removed));
        }
    }

    @Inject(method = {"onSlotChanged", "func_75218_e"}, at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshAfterChange(CallbackInfo callbackInfo) {
        ItemStack current = arcaneCore$currentStack();
        if (ThermalUpgradeSlotLogic.isUpgrade(current)
                || ThermalUpgradeSlotLogic.isUpgrade(arcaneCore$lastStack)) {
            ThermalUpgradeGuiRestart.refreshTileState(arcaneCore$myTile);
            int removedLevel = ThermalUpgradeSlotLogic.isUpgrade(arcaneCore$lastStack)
                    && !ThermalUpgradeSlotLogic.isUpgrade(current)
                    ? ThermalUpgradeSlotLogic.getUpgradeLevel(arcaneCore$lastStack) : -1;
            ThermalUpgradeMutationCoordinator.observeSlotMutation(
                    arcaneCore$myTile, removedLevel);
        }
        arcaneCore$lastStack = current.copy();
    }

    /**
     * SlotAugment already calls updateAugmentStatus from its original onSlotChanged.
     * Do not recalculate here as well: doing so shrinks the backing array in the middle
     * of Container.slotClick before the vanilla notification has finished.
     */
}
