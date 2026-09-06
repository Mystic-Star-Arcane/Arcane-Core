package com.arcanecore.thermal;

import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import cofh.api.tileentity.IUpgradeable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;

/** Reopens a Thermal machine GUI after its original augment slots change. */
public final class ThermalUpgradeGuiRestart {
    private static final Map<IAugmentable, PendingRestart> PENDING = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> EXACT_RESIZE = new ThreadLocal<>();
    private static final Map<EntityPlayerMP, PendingReopen> REOPEN =
            new WeakHashMap<>();

    private static final class PendingRestart {
        private final int removedLevel;

        private PendingRestart(int removedLevel) {
            this.removedLevel = removedLevel;
        }
    }

    private static final class PendingReopen {
        private final TileAugmentableSecure tile;
        private final ItemStack cursor;

        private PendingReopen(TileAugmentableSecure tile, ItemStack cursor) {
            this.tile = tile;
            this.cursor = cursor;
        }
    }

    private ThermalUpgradeGuiRestart() {
    }

    /**
     * Fixes the client-only stale augment array before Thermal constructs a
     * replacement container. The old array can remain at nine entries after
     * a server-side 9 -> 6 downgrade because it was kept alive for the old
     * screen. Resizing the TileEntity itself lets Thermal create the normal
     * six augment slots; the player's inventory slot list is never edited.
     */
    public static void prepareClientAugmentSlots(IAugmentable tile) {
        if (!(tile instanceof TileEntity)
                || ((TileEntity) tile).getWorld() == null
                || !((TileEntity) tile).getWorld().isRemote
                || !(tile instanceof IUpgradeable)) {
            return;
        }
        ItemStack[] current = tile.getAugmentSlots();
        int target = Math.max(0, ThermalUpgradeSlotLogic.getLogicalSlotCount(tile));
        if (current == null || current.length == target) {
            return;
        }

        ItemStack[] resized = new ItemStack[target];
        for (int i = 0; i < target; i++) {
            resized[i] = i < current.length && current[i] != null
                    && !current[i].isEmpty() ? current[i].copy() : ItemStack.EMPTY;
        }
        Field augmentField = findClientAugmentArrayField(tile, current);
        if (augmentField == null) {
            return;
        }
        try {
            augmentField.set(tile, resized);
            resizeClientAugmentStatus(tile, target);
        } catch (Throwable ignored) {
            // A legacy CoFH field layout must not prevent the GUI from opening.
        }
    }

    private static Field findClientAugmentArrayField(IAugmentable tile,
                                                      ItemStack[] current) {
        Field namedFallback = null;
        Field typeFallback = null;
        for (Class<?> type = tile.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getType() != ItemStack[].class) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    if (field.get(tile) == current) {
                        return field;
                    }
                    String name = field.getName().toLowerCase();
                    if (name.contains("augment")) {
                        namedFallback = field;
                    } else if (typeFallback == null) {
                        typeFallback = field;
                    }
                } catch (Throwable ignored) {
                    // Try the next superclass field.
                }
            }
        }
        return namedFallback == null ? typeFallback : namedFallback;
    }

    private static void resizeClientAugmentStatus(IAugmentable tile, int target) {
        Field namedFallback = null;
        Field typeFallback = null;
        for (Class<?> type = tile.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getType() != boolean[].class) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    String name = field.getName().toLowerCase();
                    if (name.contains("augment") || name.contains("status")) {
                        namedFallback = field;
                    } else if (typeFallback == null) {
                        typeFallback = field;
                    }
                } catch (Throwable ignored) {
                    // Try the next superclass field.
                }
            }
        }
        Field statusField = namedFallback == null ? typeFallback : namedFallback;
        if (statusField == null) {
            return;
        }
        boolean[] current;
        try {
            current = (boolean[]) statusField.get(tile);
        } catch (IllegalAccessException ignored) {
            return;
        }
        if (current != null && current.length == target) {
            return;
        }
        boolean[] resized = new boolean[target];
        if (current != null) {
            System.arraycopy(current, 0, resized, 0,
                    Math.min(current.length, resized.length));
        }
        try {
            statusField.set(tile, resized);
        } catch (IllegalAccessException ignored) {
            // Keep the client GUI usable if a legacy field is inaccessible.
        }
    }

    public static void requestGuiRestart(IAugmentable tile) {
        if (ThermalUpgradeMutationCoordinator.isTilePending(tile)) {
            return;
        }
        requestGuiRestart(tile, -1);
    }

    public static void requestGuiRestartAfterRemoval(IAugmentable tile,
                                                        int removedLevel) {
        if (ThermalUpgradeMutationCoordinator.isTilePending(tile)) {
            return;
        }
        // decrStackSize does not invoke Slot.onSlotChanged. Keep the removed
        // tier with the pending request and perform the complete transition
        // after the old container has finished the click.
        if (!(tile instanceof TileEntity) || !hasOpenAugmentGui((TileEntity) tile)) {
            ThermalUpgradeSlotLogic.reconcileAfterMutation(tile, removedLevel);
            normalizeAugmentSlotsForTransition(tile);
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
        if (baseTile instanceof IAugmentable
                && ThermalUpgradeMutationCoordinator.isTilePending((IAugmentable) baseTile)) {
            return;
        }
        // Do not replace a container from inside detectAndSendChanges. That
        // method is still iterating the old SlotAugment list. The player-tick
        // fallback below performs the restart at a safe container boundary.
    }

    /** Fallback for environments where container synchronization is skipped. */
    public static void processPendingForPlayer(EntityPlayerMP player) {
        if (player == null || player.world == null || player.world.isRemote) {
            return;
        }

        PendingReopen reopen;
        synchronized (REOPEN) {
            reopen = REOPEN.get(player);
        }
        if (reopen != null) {
            if (player.openContainer != player.inventoryContainer) {
                return;
            }
            synchronized (REOPEN) {
                REOPEN.remove(player);
            }
            reopen.tile.openGui(player);
            player.inventory.setItemStack(reopen.cursor.copy());
            player.inventory.markDirty();
            player.updateHeldItem();
            Container newContainer = player.openContainer;
            if (newContainer != null && newContainer != player.inventoryContainer) {
                player.sendContainerToPlayer(newContainer);
            }
            return;
        }

        if (player.openContainer == null || player.openContainer == player.inventoryContainer) {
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
                if (candidateTile.getWorld() != player.world
                        || !isContainerForTile(player, candidate)) {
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

    /**
     * Returns whether the client still has an old Thermal augment container
     * open for this tile. Tile packets can arrive before the close-window
     * packet; shrinking the backing array in that interval crashes CoFH's
     * SlotAugment renderer. Reflection keeps this common class safe on a
     * dedicated server.
     */
    public static boolean isClientContainerOpenFor(IAugmentable tile) {
        if (!(tile instanceof TileEntity)
                || ((TileEntity) tile).getWorld() == null
                || !((TileEntity) tile).getWorld().isRemote) {
            return false;
        }
        try {
            Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft");
            Object minecraft = minecraftClass.getMethod("getMinecraft").invoke(null);
            Object clientPlayer = null;
            for (String name : new String[]{"player", "field_71439_g"}) {
                try {
                    java.lang.reflect.Field field = minecraftClass.getDeclaredField(name);
                    field.setAccessible(true);
                    clientPlayer = field.get(minecraft);
                    if (clientPlayer != null) {
                        break;
                    }
                } catch (NoSuchFieldException ignored) {
                    // Try the next MCP/notch name.
                }
            }
            if (clientPlayer == null) {
                return false;
            }
            java.lang.reflect.Field openField = null;
            for (String name : new String[]{"openContainer", "field_71070_bA"}) {
                try {
                    openField = clientPlayer.getClass().getField(name);
                    break;
                } catch (NoSuchFieldException ignored) {
                    try {
                        openField = clientPlayer.getClass().getDeclaredField(name);
                        openField.setAccessible(true);
                        break;
                    } catch (NoSuchFieldException ignoredAgain) {
                        // Try the next MCP/notch name.
                    }
                }
            }
            if (openField == null) {
                return true;
            }
            Object value = openField.get(clientPlayer);
            if (!(value instanceof Container)
                    || value == clientPlayer.getClass().getField("inventory").get(clientPlayer)) {
                return false;
            }
            Container container = (Container) value;
            if (ThermalUpgradeContainerTracker.contains(container, tile)) {
                return true;
            }
            for (Object slot : container.inventorySlots) {
                if (slot != null
                        && slot.getClass().getName().contains("SlotAugment")) {
                    return true;
                }
            }
            return false;
        } catch (Throwable ignored) {
            // Conservatively keep the old backing array until the next
            // container is created; this prevents the render-time crash.
            return true;
        }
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
        IBlockState state = world.getBlockState(core.getPos());
        world.notifyBlockUpdate(core.getPos(), state, state, 3);
        world.markBlockRangeForRenderUpdate(
                core.getPos().getX(), core.getPos().getY(), core.getPos().getZ(),
                core.getPos().getX(), core.getPos().getY(), core.getPos().getZ());
        core.sendTilePacket(Side.CLIENT);
    }

    /** Sends the final level NBT directly to nearby clients before reopening the GUI. */
    private static void sendImmediateTileUpdate(TileCore core, World world) {
        NBTTagCompound tag = new NBTTagCompound();
        core.writeToNBT(tag);
        if (core instanceof IUpgradeable) {
            tag.setByte("Level", (byte) ((IUpgradeable) core).getLevel());
        }
        if (core instanceof TileAugmentableSecure) {
            tag.setBoolean("Creative", ((TileAugmentableSecure) core).isCreative);
        }
        SPacketUpdateTileEntity packet = new SPacketUpdateTileEntity(
                core.getPos(), 0, tag);
        for (EntityPlayer player : world.playerEntities) {
            if (!(player instanceof EntityPlayerMP)) {
                continue;
            }
            double dx = player.posX - (core.getPos().getX() + 0.5D);
            double dy = player.posY - (core.getPos().getY() + 0.5D);
            double dz = player.posZ - (core.getPos().getZ() + 0.5D);
            if (dx * dx + dy * dy + dz * dz <= 4096.0D) {
                ((EntityPlayerMP) player).connection.sendPacket(packet);
            }
        }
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
        Boolean previous = EXACT_RESIZE.get();
        EXACT_RESIZE.set(Boolean.TRUE);
        try {
            // Recompute until the real backing array has the exact number of
            // slots for the final level. This is intentionally checked after
            // every pass because updateAugmentStatus may lower the level and
            // the following setLevel call may then expose another stale
            // backing length to the old container transition.
            for (int pass = 0; pass < 4; pass++) {
                tile.updateAugmentStatus();
                ThermalUpgradeSlotLogic.setMachineLevelForGuiRestart(
                        tile, ((IUpgradeable) tile).getLevel());
                ItemStack[] slots = tile.getAugmentSlots();
                if (slots != null
                        && slots.length == ThermalUpgradeSlotLogic.getLogicalSlotCount(tile)) {
                    break;
                }
            }
        } finally {
            if (previous == null) {
                EXACT_RESIZE.remove();
            } else {
                EXACT_RESIZE.set(previous);
            }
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

        // Phase 1: close the old container while its SlotAugment list is still
        // intact. Restore the cursor immediately after close so it never
        // disappears from the player's mouse stack.
        player.inventory.setItemStack(ItemStack.EMPTY);
        player.closeContainer();
        player.inventory.setItemStack(cursor);
        player.inventory.markDirty();
        player.updateHeldItem();

        // State migration happens only after the old container is closed.
        ThermalUpgradeSlotLogic.reconcileAfterMutation((IAugmentable) tile,
                pending.removedLevel);
        normalizeAugmentSlotsForTransition((IAugmentable) tile);
        refreshTileState(tile);

        // Phase 2 is deliberately performed on the next player tick, after
        // the client has received the close-window packet.
        synchronized (REOPEN) {
            REOPEN.put(player, new PendingReopen(tile, cursor.copy()));
        }
    }
}
