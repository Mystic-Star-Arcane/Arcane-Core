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
        if (world == null || world.isRemote) {
            return;
        }
        EntityPlayerMP openPlayer = null;
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP && player.openContainer == container) {
                openPlayer = (EntityPlayerMP) player;
                break;
            }
        }
        if (openPlayer == null || !consumeRequest(tile)) {
            return;
        }

        // decrStackSize bypasses Slot.onSlotChanged; recalculate before the
        // old container is closed so dependent upgrades are returned now.
        tile.updateAugmentStatus();
        refreshTileState(tile);
        restart(openPlayer, (TileAugmentableSecure) baseTile);
    }

    /** Fallback for environments where container synchronization is skipped. */
    public static void processPendingForPlayer(EntityPlayerMP player) {
        if (player == null || player.world == null || player.world.isRemote
                || !(player.openContainer instanceof ContainerTileAugmentable)) {
            return;
        }
        IAugmentable target = null;
        double bestDistance = 64.0D;
        synchronized (PENDING) {
            for (Map.Entry<IAugmentable, Boolean> entry : PENDING.entrySet()) {
                IAugmentable candidate = entry.getKey();
                if (!(candidate instanceof TileAugmentableSecure)
                        || !(candidate instanceof TileEntity)) {
                    continue;
                }
                TileEntity candidateTile = (TileEntity) candidate;
                if (candidateTile.getWorld() != player.world) {
                    continue;
                }
                double dx = player.posX - (candidateTile.getPos().getX() + 0.5D);
                double dy = player.posY - (candidateTile.getPos().getY() + 0.5D);
                double dz = player.posZ - (candidateTile.getPos().getZ() + 0.5D);
                double distance = dx * dx + dy * dy + dz * dz;
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    target = candidate;
                }
            }
            if (target != null) {
                PENDING.remove(target);
            }
        }
        if (target instanceof TileAugmentableSecure) {
            target.updateAugmentStatus();
            refreshTileState(target);
            restart(player, (TileAugmentableSecure) target);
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
        cursor = cursor == null || cursor.isEmpty() ? ItemStack.EMPTY : cursor.copy();

        // Clear the cursor before closing the old container so its close hook
        // cannot drop or overwrite the item held by the mouse.
        player.inventory.setItemStack(ItemStack.EMPTY);
        player.closeContainer();

        normalizeAugmentSlots((IAugmentable) tile);
        refreshTileState(tile);
        tile.openGui(player);

        player.inventory.setItemStack(cursor);
        player.inventory.markDirty();
        player.updateHeldItem();
        Container newContainer = player.openContainer;
        if (newContainer != null && newContainer != player.inventoryContainer) {
            player.sendContainerToPlayer(newContainer);
        }
    }
}
