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
    private static final Map<IAugmentable, PendingRestart> PENDING = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> EXACT_RESIZE = new ThreadLocal<>();

    private static final class PendingRestart {
        private final int removedLevel;

        private PendingRestart(int removedLevel) {
            this.removedLevel = removedLevel;
        }
    }

    private ThermalUpgradeGuiRestart() {
    }

    public static void requestGuiRestart(IAugmentable tile) {
        requestGuiRestart(tile, -1);
    }

    public static void requestGuiRestartAfterRemoval(IAugmentable tile,
                                                        int removedLevel) {
        // decrStackSize does not invoke Slot.onSlotChanged. Keep the removed
        // tier with the pending request and perform the complete transition
        // after the old container has finished the click.
        if (!(tile instanceof TileEntity) || !hasOpenAugmentGui((TileEntity) tile)) {
            ThermalUpgradeSlotLogic.reconcileAfterMutation(tile, removedLevel);
            refreshTileState(tile);
            return;
        }
        requestGuiRestart(tile, removedLevel);
    }

    private static void requestGuiRestart(IAugmentable tile, int removedLevel) {
        if (!(tile instanceof TileEntity)) {
            return;
        }
        World world = ((TileEntity) tile).getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        if (!hasOpenAugmentGui((TileEntity) tile)) {
            return;
        }
        synchronized (PENDING) {
            PendingRestart previous = PENDING.get(tile);
            if (previous == null) {
                PENDING.put(tile, new PendingRestart(removedLevel));
            } else if (removedLevel >= 0
                    && (previous.removedLevel < 0 || removedLevel < previous.removedLevel)) {
                PENDING.put(tile, new PendingRestart(removedLevel));
            }
        }
    }

    private static boolean hasOpenAugmentGui(TileEntity tile) {
        World world = tile.getWorld();
        if (world == null) {
            return false;
        }
        for (EntityPlayer player : world.playerEntities) {
            if (!isContainerForTile(player, (IAugmentable) tile)) {
                continue;
            }
            double dx = player.posX - (tile.getPos().getX() + 0.5D);
            double dy = player.posY - (tile.getPos().getY() + 0.5D);
            double dz = player.posZ - (tile.getPos().getZ() + 0.5D);
            if (dx * dx + dy * dy + dz * dz <= 64.0D) {
                return true;
            }
        }
        return false;
    }

    /**
     * The tracker is exact when its constructor mixin is applied. The
     * distance/type fallback keeps the transition working with Cleanroom and
     * other loaders that skip constructor injections.
     */
    private static boolean isContainerForTile(EntityPlayer player, IAugmentable tile) {
        if (player == null || player.openContainer == null
                || player.openContainer == player.inventoryContainer) {
            return false;
        }
        if (ThermalUpgradeContainerTracker.contains(player.openContainer, tile)) {
            return true;
        }
        if (!(player.openContainer instanceof ContainerTileAugmentable)
                || !(tile instanceof TileEntity)) {
            return false;
        }
        TileEntity tileEntity = (TileEntity) tile;
        double dx = player.posX - (tileEntity.getPos().getX() + 0.5D);
        double dy = player.posY - (tileEntity.getPos().getY() + 0.5D);
        double dz = player.posZ - (tileEntity.getPos().getZ() + 0.5D);
        return dx * dx + dy * dy + dz * dz <= 64.0D;
    }

    /**
     * Called after CoFH has finished synchronizing the old container. The
     * old container is therefore safe to close before the backing slot array
     * is reduced to the new machine level.
     */
    public static void processContainer(ContainerTileAugmentable container, TileCore baseTile) {
        // Do not replace a container from inside detectAndSendChanges. That
        // method is still iterating the old SlotAugment list. The player-tick
        // fallback below performs the restart at a safe container boundary.
    }

    /** Fallback for environments where container synchronization is skipped. */
    public static void processPendingForPlayer(EntityPlayerMP player) {
        if (player == null || player.world == null || player.world.isRemote
                || player.openContainer == null
                || player.openContainer == player.inventoryContainer) {
            return;
        }
        IAugmentable target = null;
        PendingRestart pending = null;
        double bestDistance = 64.0D;
        synchronized (PENDING) {
            for (Map.Entry<IAugmentable, PendingRestart> entry : PENDING.entrySet()) {
                IAugmentable candidate = entry.getKey();
                if (!(candidate instanceof TileAugmentableSecure)
                        || !(candidate instanceof TileEntity)) {
                    continue;
                }
                TileEntity candidateTile = (TileEntity) candidate;
                if (candidateTile.getWorld() != player.world) {
                    continue;
                }
                if (!isContainerForTile(player, candidate)) {
                    continue;
                }
                double dx = player.posX - (candidateTile.getPos().getX() + 0.5D);
                double dy = player.posY - (candidateTile.getPos().getY() + 0.5D);
                double dz = player.posZ - (candidateTile.getPos().getZ() + 0.5D);
                double distance = dx * dx + dy * dy + dz * dz;
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    target = candidate;
                    pending = entry.getValue();
                }
            }
            if (target != null) {
                PENDING.remove(target);
            }
        }
        if (target instanceof TileAugmentableSecure && pending != null) {
            restart(player, (TileAugmentableSecure) target, pending);
        }
    }

    public static boolean isExactResizeRequested() {
        return Boolean.TRUE.equals(EXACT_RESIZE.get());
    }

    /** Sends the changed level/augment state to the client immediately. */
    /** Sends the final tile and block state after a level transition. */
    /** Sends the final tile and block state after a level transition. */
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
        world.notifyBlockUpdate(core.getPos(), world.getBlockState(core.getPos()),
                world.getBlockState(core.getPos()), 3);
        world.markBlockRangeForRenderUpdate(
                core.getPos().getX(), core.getPos().getY(), core.getPos().getZ(),
                core.getPos().getX(), core.getPos().getY(), core.getPos().getZ());
        core.sendTilePacket(Side.CLIENT);
    }

    /** Shrinks the backing array after the old GUI has been closed. */
    public static void normalizeAugmentSlots(IAugmentable tile) {
        normalizeAugmentSlotsForTransition(tile);
    }

    public static void normalizeAugmentSlotsForTransition(IAugmentable tile) {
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

    private static PendingRestart consumeRequest(IAugmentable tile) {
        synchronized (PENDING) {
            return PENDING.remove(tile);
        }
    }

    private static void restart(EntityPlayerMP player, TileAugmentableSecure tile,
                                 PendingRestart pending) {
        ItemStack cursor = player.inventory.getItemStack();
        cursor = cursor == null || cursor.isEmpty() ? ItemStack.EMPTY : cursor.copy();

        // Close first. No state transition is allowed while the old container
        // can still index the previous augment array.
        player.inventory.setItemStack(ItemStack.EMPTY);
        player.closeContainer();

        ThermalUpgradeSlotLogic.reconcileAfterMutation((IAugmentable) tile,
                pending.removedLevel);
        normalizeAugmentSlotsForTransition((IAugmentable) tile);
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
