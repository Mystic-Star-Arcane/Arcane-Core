package com.arcanecore.mixin;

import com.arcanecore.thermal.IArcaneMachineEnergy;
import com.arcanecore.thermal.ParallelAugmentLogic;
import com.arcanecore.thermal.ReceptionCoilLogic;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import com.arcanecore.thermal.IArcaneUpgradeState;
import cofh.api.core.IAugmentable;
import cofh.api.item.IUpgradeItem;
import cofh.api.item.IUpgradeItem.UpgradeType;
import cofh.core.block.TileCore;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.init.CoreProps;
import cofh.core.network.PacketBase;
import cofh.api.tileentity.IUpgradeable;
import cofh.thermalexpansion.block.machine.TileMachineBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

/** Validates custom augments and makes Thermal upgrade items live in the original augment slots. */
@Mixin(value = TileAugmentableSecure.class, remap = false)
public abstract class TileAugmentableSecureMixin implements IArcaneUpgradeState {
    @Shadow(remap = false)
    protected ItemStack[] augments;

    @Shadow(remap = false)
    protected boolean[] augmentStatus;

    @Shadow(remap = false)
    protected byte level;

    @Shadow(remap = false)
    public boolean isCreative;

    @Shadow(remap = false)
    protected abstract int getNumAugmentSlots(int level);

    @Shadow(remap = false)
    protected abstract void setLevelFlags();

    @Shadow(remap = false)
    protected abstract boolean setLevel(int level);

    @Unique
    private int arcaneCore$energyBeforeAugmentStatus;

    @Unique
    private boolean arcaneCore$upgradeLevelManaged;

    @Unique
    private int arcaneCore$baseUpgradeLevel;

    @Unique
    private boolean arcaneCore$baseCreative;

    @Unique
    private boolean arcaneCore$baseLevelCaptured;

    @Unique
    private byte arcaneCore$levelBeforeNbt;

    @Unique
    private byte arcaneCore$levelBeforeTilePacket;

    /**
     * Establishes the pre-upgrade level before a right-click installation
     * changes the Thermal tile level. Without this, an early update callback
     * can record the already-upgraded level as the base and make a later
     * removal unable to downgrade the machine.
     */
    @Override
    @Unique
    public void arcaneCore$initializeUpgradeState(int baseLevel, boolean creative) {
        // The first installation establishes the real pre-upgrade level. Do
        // not overwrite it when a later right-click raises the same machine
        // another tier; that base is what makes a subsequent removal able to
        // downgrade through the complete chain.
        if (arcaneCore$upgradeLevelManaged) {
            return;
        }
        arcaneCore$upgradeLevelManaged = true;
        arcaneCore$baseUpgradeLevel = Math.max(0,
                Math.min(CoreProps.LEVEL_MAX, baseLevel));
        arcaneCore$baseCreative = creative;
        arcaneCore$baseLevelCaptured = true;
    }

    @Override
    @Unique
    public void arcaneCore$initializeUpgradeStateFromRemoval(ItemStack removed) {
        if (arcaneCore$upgradeLevelManaged || arcaneCore$baseLevelCaptured
                || !ThermalUpgradeSlotLogic.isUpgrade(removed)) {
            return;
        }
        IUpgradeItem item = (IUpgradeItem) removed.getItem();
        UpgradeType type = item.getUpgradeType(removed);
        int removedLevel = Math.max(0, Math.min(CoreProps.LEVEL_MAX,
                item.getUpgradeLevel(removed)));
        // For an incremental kit, the tier immediately below the removed kit
        // is the only possible base for the remaining chain. A legacy
        // conversion kit does not carry its original level, so base tier 0 is
        // the safe fallback used by the slot-managed system.
        arcaneCore$baseUpgradeLevel = type == UpgradeType.INCREMENTAL
                ? Math.max(0, removedLevel - 1) : 0;
        // Do not preserve a creative flag that came from the kit being
        // removed. Normal non-creative machines retain their original flag.
        arcaneCore$baseCreative = type == UpgradeType.CREATIVE ? false : isCreative;
        arcaneCore$upgradeLevelManaged = true;
        arcaneCore$baseLevelCaptured = true;
    }

    @Unique
    private void arcaneCore$captureBaseLevelIfNeeded() {
        if (arcaneCore$upgradeLevelManaged || arcaneCore$baseLevelCaptured) {
            return;
        }
        // This hook runs before CoFH recalculates the level for the changed
        // slot. Capture the level that existed before the first GUI-installed
        // kit, including a conversion kit installed on an already upgraded
        // machine.
        arcaneCore$baseUpgradeLevel = Math.max(0,
                Math.min(CoreProps.LEVEL_MAX, level));
        arcaneCore$baseCreative = isCreative;
        arcaneCore$baseLevelCaptured = true;
    }

    @Inject(
            method = "isValidAugment(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false
    )
    private void arcaneCore$acceptCustomAugment(ItemStack augment,
                                                 CallbackInfoReturnable<Boolean> callbackInfo) {
        if (((Object) this instanceof IUpgradeable)
                && ThermalUpgradeSlotLogic.isUpgrade(augment)) {
            callbackInfo.setReturnValue(ThermalUpgradeSlotLogic.canInstallUpgrade(
                    (IAugmentable) (Object) this, augment));
            return;
        }
        if (!((Object) this instanceof TileMachineBase)) {
            return;
        }
        IAugmentable tile = (IAugmentable) this;
        if (ThermalUpgradeSlotLogic.isUpgrade(augment)) {
            callbackInfo.setReturnValue(ThermalUpgradeSlotLogic.canInstallUpgrade(tile, augment));
        } else if (ReceptionCoilLogic.isCoil(augment)) {
            callbackInfo.setReturnValue(ReceptionCoilLogic.canInstall(
                    tile, ReceptionCoilLogic.getTier(augment)));
        } else if (ParallelAugmentLogic.isParallel(augment)) {
            callbackInfo.setReturnValue(ParallelAugmentLogic.canInstall(
                    tile, ParallelAugmentLogic.getTier(augment)));
        }
    }

    @Inject(
            method = "installAugment(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false
    )
    private void arcaneCore$rejectSecondParallel(ItemStack augment,
                                                   CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)
                || !ParallelAugmentLogic.isParallel(augment)) {
            return;
        }
        IAugmentable tile = (IAugmentable) this;
        if (!ParallelAugmentLogic.canInstall(tile,
                ParallelAugmentLogic.getTier(augment))) {
            callbackInfo.setReturnValue(Boolean.FALSE);
        }
    }

    @Inject(method = "installUpgrade(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$installThermalUpgradeIntoSlot(ItemStack upgrade,
                                                            CallbackInfoReturnable<Boolean> callbackInfo) {
        if (((Object) this instanceof IUpgradeable)
                && ThermalUpgradeSlotLogic.isUpgrade(upgrade)) {
            callbackInfo.setReturnValue(ThermalUpgradeSlotLogic.installIntoSlot(
                    (IAugmentable) (Object) this, upgrade));
        }
    }

    @Inject(method = "installAugmentToSlot", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$validateCustomAugmentSlot(int slot,
                                                       CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!((Object) this instanceof TileMachineBase)) {
            return;
        }
        IAugmentable tile = (IAugmentable) (Object) this;
        ItemStack[] slots = tile.getAugmentSlots();
        if (slot < 0 || slot >= slots.length) {
            return;
        }
        if (slot >= ThermalUpgradeSlotLogic.getLogicalSlotCount(tile)) {
            callbackInfo.setReturnValue(Boolean.FALSE);
            return;
        }
        // Slot insertion can be the first time this tile enters the
        // slot-managed upgrade system. Capture the level before CoFH's
        // original method recalculates the machine, otherwise the upgraded
        // level can be mistaken for the permanent base level on removal.
        if (!arcaneCore$upgradeLevelManaged) {
            arcaneCore$captureBaseLevelIfNeeded();
        }
        if (ParallelAugmentLogic.isParallel(slots[slot])) {
            callbackInfo.setReturnValue(ParallelAugmentLogic.isAllowedParallelSlot(tile, slot));
        } else if (ReceptionCoilLogic.isCoil(slots[slot])) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "updateAugmentStatus", at = @At("HEAD"), remap = false)
    private void arcaneCore$prepareAugmentStatus(CallbackInfo callbackInfo) {
        if ((Object) this instanceof TileMachineBase) {
            TileMachineBase machine = (TileMachineBase) (Object) this;
            arcaneCore$energyBeforeAugmentStatus = machine.getEnergyStorage().getEnergyStored();
            ParallelAugmentLogic.removeExtraParallelAugments(machine);
        }

        // Window sync applies one slot at a time. The current tier on the
        // client comes from the tile packet, including while that list is partial.
        World world = ((TileEntity) (Object) this).getWorld();
        if (world != null && world.isRemote) {
            return;
        }
        if (!((Object) this instanceof cofh.api.tileentity.IUpgradeable)) {
            return;
        }
        ThermalUpgradeSlotLogic.PendingBaseState pending =
                ThermalUpgradeSlotLogic.consumePendingBaseState((IAugmentable) (Object) this);
        boolean hasThermalUpgrade = ThermalUpgradeSlotLogic.hasUpgrade(augments);
        if (!arcaneCore$upgradeLevelManaged && pending != null) {
            arcaneCore$upgradeLevelManaged = true;
            arcaneCore$baseUpgradeLevel = Math.max(0,
                    Math.min(CoreProps.LEVEL_MAX, pending.level));
            arcaneCore$baseCreative = pending.creative;
            arcaneCore$baseLevelCaptured = true;
        }
        if (!arcaneCore$upgradeLevelManaged && !hasThermalUpgrade) {
            // Record the level while the machine still contains no custom
            // Thermal kit. A later GUI insertion must not mistake the level
            // after installation for the permanent base level.
            arcaneCore$captureBaseLevelIfNeeded();
            return;
        }
        if (!arcaneCore$upgradeLevelManaged && hasThermalUpgrade) {
            arcaneCore$upgradeLevelManaged = true;
            // If an old tile was saved before the managed-state NBT was
            // introduced, infer the base from the kits that remain. This is
            // only a legacy fallback; normal installations capture the base
            // before the first kit changes the level.
            if (!arcaneCore$baseLevelCaptured) {
                arcaneCore$baseUpgradeLevel = arcaneCore$inferBaseUpgradeLevel(augments);
                arcaneCore$baseCreative = isCreative;
                arcaneCore$baseLevelCaptured = true;
            }
        }
        if (!arcaneCore$upgradeLevelManaged) {
            return;
        }

        // Do not evict dependent kits from here. SlotAugment calls this method
        // while Container.slotClick is still moving the cursor stack. Returning
        // items to the player at this point changes the inventory order before
        // the mutation coordinator can snapshot it. The coordinator performs
        // this cleanup after the old GUI has been closed, inside its return
        // transaction.
        int targetLevel = ThermalUpgradeSlotLogic.getEffectiveLevel(
                augments, arcaneCore$baseUpgradeLevel);
        if (targetLevel != level) {
            setLevel(targetLevel);
        }
        isCreative = arcaneCore$baseCreative || ThermalUpgradeSlotLogic.hasCreativeUpgrade(augments);
    }

    @Inject(method = "updateAugmentStatus", at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshReceptionCoilStorage(CallbackInfo callbackInfo) {
        if ((Object) this instanceof IArcaneMachineEnergy) {
            ((IArcaneMachineEnergy) (Object) this).arcaneCore$applyEnergyAugments(arcaneCore$energyBeforeAugmentStatus);
        }
    }

    @Unique
    private int arcaneCore$inferBaseUpgradeLevel(ItemStack[] stacks) {
        int current = Math.max(0, Math.min(CoreProps.LEVEL_MAX, level));
        int minimumIncrementalBase = Integer.MAX_VALUE;
        boolean hasIncremental = false;
        boolean hasFullOrCreative = false;
        if (stacks != null) {
            for (ItemStack stack : stacks) {
                if (!ThermalUpgradeSlotLogic.isUpgrade(stack)) {
                    continue;
                }
                IUpgradeItem item = (IUpgradeItem) stack.getItem();
                UpgradeType type = item.getUpgradeType(stack);
                if (type == UpgradeType.INCREMENTAL) {
                    hasIncremental = true;
                    minimumIncrementalBase = Math.min(minimumIncrementalBase,
                            Math.max(0, item.getUpgradeLevel(stack) - 1));
                } else if (type == UpgradeType.FULL || type == UpgradeType.CREATIVE) {
                    hasFullOrCreative = true;
                }
            }
        }
        if (hasIncremental) {
            return Math.max(0, Math.min(CoreProps.LEVEL_MAX, minimumIncrementalBase));
        }
        // A legacy conversion/creative kit does not encode the level from
        // which it was applied. The stable default for an unmanaged legacy
        // kit is the base Thermal tier rather than the already-converted tier.
        if (hasFullOrCreative) {
            return 0;
        }
        return current;
    }

    /**
     * The vanilla method assumes levels only increase. Our slot-driven level can decrease,
     * so resize safely and return items that no longer fit in the original augment slots.
     */
    @Inject(method = "setLevel(I)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$resizeAugmentSlotsSafely(int requestedLevel,
                                                      CallbackInfoReturnable<Boolean> callbackInfo) {
        TileEntity tileEntity = (TileEntity) (Object) this;
        // Keep the client-side backing array alive while an old Thermal GUI is
        // still rendering its slots.  The server has already closed the old
        // container before shrinking the real array; shrinking the client
        // array from the tile packet races the old screen and makes the
        // vanilla/CoFH SlotAugment render an index that no longer exists.
        boolean clientStateSync = tileEntity.getWorld() != null
                && tileEntity.getWorld().isRemote;
        boolean exactResize = ThermalUpgradeGuiRestart.isExactResizeRequested()
                || (clientStateSync
                && !ThermalUpgradeGuiRestart.isClientContainerOpenFor(
                (IAugmentable) (Object) this));
        if (!arcaneCore$upgradeLevelManaged && !clientStateSync && !exactResize) {
            return;
        }
        int targetLevel = Math.max(0, Math.min(CoreProps.LEVEL_MAX, requestedLevel));
        ItemStack[] oldAugments = augments == null ? new ItemStack[0] : augments;
        int targetSlots = Math.max(0, getNumAugmentSlots(targetLevel));
        // Keep the backing array large enough for SlotAugment instances that
        // belong to an already-open Thermal GUI. CoFH's container keeps those
        // slots until the GUI closes, and its original getStack() indexes the
        // array directly. The logical slot count is still controlled by the
        // machine level when a new container is created.
        int backingSlots = exactResize
                ? targetSlots : Math.max(targetSlots, oldAugments.length);
        if (exactResize && !clientStateSync) {
            ThermalUpgradeSlotLogic.compactUpgradeItemsForSlots(oldAugments, targetSlots);
        }
        ItemStack[] nextAugments = new ItemStack[backingSlots];
        Arrays.fill(nextAugments, ItemStack.EMPTY);
        int copied = Math.min(oldAugments.length, nextAugments.length);
        for (int i = 0; i < copied; i++) {
            ItemStack oldStack = oldAugments[i];
            nextAugments[i] = oldStack == null || oldStack.isEmpty()
                    ? ItemStack.EMPTY : oldStack.copy();
        }
        // The non-exact path is allowed to update the level while an old
        // container still exists, but must not move or return any slot item.
        // Returning here changes the player's inventory during slotClick and
        // is the source of both backpack reordering and stale downgrade state.
        if (exactResize && !clientStateSync && targetSlots < oldAugments.length) {
            for (int i = targetSlots; i < oldAugments.length; i++) {
                if (oldAugments[i] != null && !oldAugments[i].isEmpty()) {
                    ThermalUpgradeSlotLogic.returnStackToPlayerOrDrop(
                            (TileEntity) (Object) this, oldAugments[i]);
                }
            }
        }
        level = (byte) targetLevel;
        augments = nextAugments;
        augmentStatus = new boolean[backingSlots];
        setLevelFlags();
        callbackInfo.setReturnValue(Boolean.TRUE);
    }

    @Inject(method = {"readFromNBT", "func_145839_a"}, at = @At("HEAD"), remap = false)
    private void arcaneCore$readUpgradeState(NBTTagCompound nbt, CallbackInfo callbackInfo) {
        arcaneCore$levelBeforeNbt = level;
        arcaneCore$upgradeLevelManaged = nbt.getBoolean("ArcaneUpgradeLevelManaged");
        arcaneCore$baseLevelCaptured = arcaneCore$upgradeLevelManaged;
        arcaneCore$baseUpgradeLevel = Math.max(0, Math.min(CoreProps.LEVEL_MAX,
                nbt.getInteger("ArcaneUpgradeBaseLevel")));
        arcaneCore$baseCreative = nbt.getBoolean("ArcaneUpgradeBaseCreative");
    }

    /**
     * CoFH's model bakery includes the tile level in its client-side model
     * key. Some 1.12 network paths update the tile NBT without invalidating
     * that cached model, leaving the old tier visible until the block is
     * broken. Explicitly invalidate the render range after a level packet.
     */
    @Inject(method = {"readFromNBT", "func_145839_a"}, at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshClientModelAfterSync(NBTTagCompound nbt,
                                                         CallbackInfo callbackInfo) {
        TileEntity tile = (TileEntity) (Object) this;
        if (tile.getWorld() == null || !tile.getWorld().isRemote
                || arcaneCore$levelBeforeNbt == level) {
            return;
        }
        tile.getWorld().markBlockRangeForRenderUpdate(
                tile.getPos().getX(), tile.getPos().getY(), tile.getPos().getZ(),
                tile.getPos().getX(), tile.getPos().getY(), tile.getPos().getZ());
    }

    @Inject(method = "handleTilePacket", at = @At("HEAD"), remap = false)
    private void arcaneCore$rememberLevelBeforeTilePacket(PacketBase payload,
                                                            CallbackInfo callbackInfo) {
        arcaneCore$levelBeforeTilePacket = level;
    }

    /**
     * Thermal's normal wrench rotation calls callBlockUpdate after its tile
     * packet. Perform that same client-side invalidation after an upgrade
     * packet so the model bakery and block name do not remain at the old tier
     * until the block is rotated or broken.
     */
    @Inject(method = "handleTilePacket", at = @At("RETURN"), remap = false)
    private void arcaneCore$refreshClientModelAfterTilePacket(PacketBase payload,
                                                                CallbackInfo callbackInfo) {
        TileEntity tile = (TileEntity) (Object) this;
        if (tile.getWorld() == null || !tile.getWorld().isRemote) {
            return;
        }
        ((TileCore) (Object) this).callBlockUpdate();
        tile.getWorld().notifyBlockUpdate(tile.getPos(),
                tile.getWorld().getBlockState(tile.getPos()),
                tile.getWorld().getBlockState(tile.getPos()), 3);
        tile.getWorld().markBlockRangeForRenderUpdate(
                tile.getPos().getX(), tile.getPos().getY(), tile.getPos().getZ(),
                tile.getPos().getX(), tile.getPos().getY(), tile.getPos().getZ());
    }

    @Inject(method = {"writeToNBT", "func_189515_b"}, at = @At("RETURN"), remap = false)
    private void arcaneCore$writeUpgradeState(NBTTagCompound nbt,
                                               CallbackInfoReturnable<NBTTagCompound> callbackInfo) {
        if (arcaneCore$upgradeLevelManaged) {
            nbt.setBoolean("ArcaneUpgradeLevelManaged", true);
            nbt.setInteger("ArcaneUpgradeBaseLevel", arcaneCore$baseUpgradeLevel);
            nbt.setBoolean("ArcaneUpgradeBaseCreative", arcaneCore$baseCreative);
        }
    }
}
