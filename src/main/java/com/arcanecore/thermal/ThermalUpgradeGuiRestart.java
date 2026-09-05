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
        // decrStackSize does not invoke Slot.onSlotChanged. Reconcile while
        // the old container still owns a padded backing array; the array is
        // not shrunk until restart() closes that container.
        ThermalUpgradeSlotLogic.reconcileAfterMutation(tile, removedLevel);
        refreshTileState(tile);
        // The transition is already reconciled. Passing -1 prevents the
        // second pass from removing unrelated kits during GUI reconstruction.
        requestGuiRestart(tile, -1);
    }

    private static void requestGuiRestart(IAugmentable tile, int removedLevel) {
        if (!(tile instanceof TileEntity)) {
            return;
        }
        World world = ((TileEntity) tile).getWorld();
        if (world == null || world.isRemote) {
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
        if (openPlayer == null) {
            return;
        }
        PendingRestart pending = consumeRequest(tile);
        if (pending != null) {
            restart(openPlayer, (TileAugmentableSecure) baseTile, pending);
        }
    }

    /** Fallback for environments where container synchronization is skipped. */
    public static void processPendingForPlayer(EntityPlayerMP player) {
        if (player == null || player.world == null || player.world.isRemote
                || !(player.openContainer instanceof ContainerTileAugmentable)) {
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
