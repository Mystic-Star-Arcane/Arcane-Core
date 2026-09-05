package com.arcanecore.thermal;

import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import cofh.api.tileentity.IUpgradeable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;

import java.util.Map;
import java.util.WeakHashMap;

/** Reopens a Thermal machine GUI after its original augment slots change. */
public final class ThermalUpgradeGuiRestart {
    private static final Map<IAugmentable, Boolean> PENDING = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> EXACT_RESIZE = new ThreadLocal<>();

    private ThermalUpgradeGuiRestart() {
    }

    public static void requestGuiRestart(IAugmentable tile) {
        if (!(tile instanceof TileEntity)) {
            return;
        }
        World world = ((TileEntity) tile).getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        synchronized (PENDING) {
            PENDING.put(tile, Boolean.TRUE);
        }
    }

    /**
     * Called after CoFH has finished synchronizing the old container. The
     * old container is therefore safe to close before the backing slot array
     * is reduced to the new machine level.
     */
    public static void processContainer(ContainerTileAugmentable container, TileCore baseTile) {
        if (!(baseTile instanceof TileAugmentableSecure)
                || !(baseTile instanceof IAugmentable)
                || !(baseTile instanceof IUpgradeable)) {
            return;
        }
        IAugmentable tile = (IAugmentable) baseTile;
        World world = baseTile.getWorld();
        if (world == null || world.isRemote || !consumeRequest(tile)) {
            return;
        }

        // SlotAugment.decrStackSize removes the stack directly and does not
        // call onSlotChanged. Recalculate before closing the old container so
        // the machine level and any dependent upgrades are current when the
        // replacement GUI is created.
        tile.updateAugmentStatus();
        refreshTileState(tile);

        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP && player.openContainer == container) {
                restart((EntityPlayerMP) player, (TileAugmentableSecure) baseTile);
                return;
            }
        }
    }

    public static boolean isExactResizeRequested() {
        return Boolean.TRUE.equals(EXACT_RESIZE.get());
    }

    /** Sends the changed level/augment state to the client immediately. */
    public static void refreshTileState(IAugmentable tile) {
        if (!(tile instanceof TileCore)) {
            return;
        }
        TileCore core = (TileCore) tile;
        World world = core.getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        core.markChunkDirty();
        core.callBlockUpdate();
        core.sendTilePacket(Side.CLIENT);
    }

    /** Shrinks the backing array after the old GUI has been closed. */
    public static void normalizeAugmentSlots(IAugmentable tile) {
        if (!(tile instanceof TileAugmentableSecure)
                || !(tile instanceof IUpgradeable)) {
            return;
        }
        EXACT_RESIZE.set(Boolean.TRUE);
        try {
            ThermalUpgradeSlotLogic.setMachineLevelForGuiRestart(
                    tile, ((IUpgradeable) tile).getLevel());
        } finally {
            EXACT_RESIZE.remove();
        }
    }

    private static boolean consumeRequest(IAugmentable tile) {
        synchronized (PENDING) {
            return PENDING.remove(tile) != null;
        }
    }

    private static void restart(EntityPlayerMP player, TileAugmentableSecure tile) {
        ItemStack cursor = player.inventory.getItemStack();
        cursor = cursor.isEmpty() ? ItemStack.EMPTY : cursor.copy();

        // Prevent Container.onContainerClosed implementations from dropping
        // the original cursor stack. It is restored after the new GUI opens.
        player.inventory.setItemStack(ItemStack.EMPTY);
        player.closeContainer();

        normalizeAugmentSlots((IAugmentable) tile);
        refreshTileState(tile);
        tile.openGui(player);

        player.inventory.setItemStack(cursor);
        player.updateHeldItem();
        Container newContainer = player.openContainer;
        if (newContainer != null && newContainer != player.inventoryContainer) {
            player.sendContainerToPlayer(newContainer);
        }
    }
}
