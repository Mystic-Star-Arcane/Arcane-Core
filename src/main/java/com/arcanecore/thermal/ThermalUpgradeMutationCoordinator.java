package com.arcanecore.thermal;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import cofh.api.block.IDismantleable;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileCore;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Observes one complete Thermal augment-container click and applies the
 * resulting level/slot migration only after the old container is closed.
 * Thermal's SlotAugment mutates its backing array in the middle of slotClick;
 * an already-open ContainerTileAugmentable cannot safely use that array after
 * a level change, so the transaction must be completed at the container level.
 */
public final class ThermalUpgradeMutationCoordinator {
    private static final ThreadLocal<Container> ACTIVE = new ThreadLocal<>();
    private static final Map<Container, PlayerInventorySnapshot> PRE_CLICK_INVENTORIES =
            new WeakHashMap<>();
    private static final Map<EntityPlayerMP, ItemStack> QUICK_REMOVALS =
            new IdentityHashMap<>();
    private static final Map<EntityPlayerMP, Pending> PENDING = new IdentityHashMap<>();
    private static final Map<Container, ContainerSnapshot> CONTAINER_SNAPSHOTS =
            new java.util.WeakHashMap<>();
    private static final Map<EntityPlayerMP, PlayerObservation> PLAYER_OBSERVATIONS =
            new WeakHashMap<>();

    private ThermalUpgradeMutationCoordinator() {
    }

    public static void before(Container container, EntityPlayer player) {
        if (container != null && player instanceof EntityPlayerMP && isAugmentContainer(container)) {
            ACTIVE.set(container);
            synchronized (PRE_CLICK_INVENTORIES) {
                PRE_CLICK_INVENTORIES.put(container,
                        PlayerInventorySnapshot.take((EntityPlayerMP) player));
            }
        }
    }

    public static void remember(Container container, EntityPlayer player) {
        if (ACTIVE.get() == container) {
            ClickSnapshot.remember(container, player);
        }
    }

    public static void after(Container container, EntityPlayer player) {
        Container active = ACTIVE.get();
        ACTIVE.remove();
        if (active != container || !(player instanceof EntityPlayerMP)) {
            return;
        }
        PlayerInventorySnapshot preClickInventory;
        synchronized (PRE_CLICK_INVENTORIES) {
            preClickInventory = PRE_CLICK_INVENTORIES.get(container);
        }
        Object candidate = findAugmentable(container);
        if (!(candidate instanceof IAugmentable)) {
            ClickSnapshot.clear();
            clearPreClickInventory(container);
            clearQuickRemoval((EntityPlayerMP) player);
            return;
        }
        ClickSnapshot snapshot = ClickSnapshot.take();
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        ItemStack quickRemoved = peekQuickRemoval(serverPlayer);
        boolean removal = snapshot.hasRemoval()
                || snapshot.removedLevel() >= 0
                || quickRemoved != null && !quickRemoved.isEmpty();
        if (!snapshot.changed() && !removal) {
            clearPreClickInventory(container);
            clearQuickRemoval(serverPlayer);
            return;
        }
        queue(serverPlayer, container, (IAugmentable) candidate,
                snapshot.removedLevel(), PlayerInventorySnapshot.take(serverPlayer),
                preClickInventory == null ? snapshot.inventoryBefore() : preClickInventory,
                removal);
    }

    public static boolean handleShiftRemoval(Container container, int slotId,
                                              EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP)
                || player.world == null || player.world.isRemote
                || container == null || slotId < 0
                || slotId >= container.inventorySlots.size()
                || !isAugmentContainer(container)) {
            return false;
        }
        Slot slot = container.inventorySlots.get(slotId);
        if (slot == null || !slot.getClass().getName().contains("SlotAugment")) {
            return false;
        }
        ItemStack removed = slot.getStack();
        if (removed == null || removed.isEmpty()
                || !ThermalUpgradeSlotLogic.isUpgrade(removed)) {
            return false;
        }
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        before(container, player);
        remember(container, player);
        recordQuickRemoval(serverPlayer, removed);
        // Bypass vanilla transferStackInSlot: its old slot range compacts the
        // player's inventory when a machine drops from nine to six slots.
        slot.putStack(ItemStack.EMPTY);
        after(container, player);
        return true;
    }

    /** Prevents SlotAugment's older per-slot restart path during this click. */
    public static boolean isSlotClickActive() {
        return ACTIVE.get() != null;
    }

    /** Prevents the legacy GUI tracker from processing the same click twice. */
    public static boolean isTilePending(IAugmentable tile) {
        if (tile == null) {
            return false;
        }
        synchronized (PENDING) {
            for (Pending pending : PENDING.values()) {
                if (pending.tile == tile) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Enqueues a right-click installation after its held stack has already
     * been consumed. It uses the same safe GUI boundary as slot clicks.
     */
    public static void afterExternalMutation(EntityPlayer player, IAugmentable tile) {
        if (!(player instanceof EntityPlayerMP) || tile == null) {
            return;
        }
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        Container container = serverPlayer.openContainer;
        boolean sameTile = container != null
                && (findOpenPlayer(tile) == serverPlayer
                || findAugmentable(container) == tile
                || ThermalUpgradeContainerTracker.contains(container, tile));
        if (container == null || container == serverPlayer.inventoryContainer
                || !sameTile) {
            tile.updateAugmentStatus();
            ThermalUpgradeGuiRestart.normalizeAugmentSlotsForTransition(tile);
            ThermalUpgradeGuiRestart.refreshTileState(tile);
            if (tile instanceof TileEntity) {
                ((TileEntity) tile).markDirty();
            }
            return;
        }
        queue(serverPlayer, container, tile, -1,
                PlayerInventorySnapshot.take(serverPlayer));
    }

    /** Records the real augment array exposed by an open Thermal container. */
    public static void rememberContainer(Container container, IAugmentable tile) {
        if (container == null || tile == null) {
            return;
        }
        EntityPlayerMP player = findOpenPlayer(container, tile);
        synchronized (CONTAINER_SNAPSHOTS) {
            CONTAINER_SNAPSHOTS.put(container,
                    ContainerSnapshot.capture(container, player));
        }
    }

    /**
     * Detects slot mutations even when the runtime does not expose the MCP
     * Container.slotClick name. This is called after Thermal's own container
     * synchronization and therefore has the exact old/new slot state.
     */
    public static void observeContainer(Container container, IAugmentable tile) {
        if (container == null || tile == null) {
            return;
        }
        EntityPlayerMP player = findOpenPlayer(container, tile);
        ContainerSnapshot current = ContainerSnapshot.capture(container, player);
        ContainerSnapshot previous;
        synchronized (CONTAINER_SNAPSHOTS) {
            previous = CONTAINER_SNAPSHOTS.put(container, current);
        }
        if (previous == null || !previous.changed(current)) {
            return;
        }
        if (player == null || isPlayerPending(player) || isTilePending(tile)) {
            return;
        }
        queue(player, container, tile, previous.removedLevel(current),
                PlayerInventorySnapshot.take(player), previous.inventoryBefore,
                previous.hasRemoval(current));
    }

    /**
     * Server-tick fallback for runtimes where Container.slotClick or
     * detectAndSendChanges is not exposed under the name used by the Mixin
     * environment. The open Thermal container is sampled once per player
     * tick, so both installation and removal use the same transition path.
     */
    public static void observePlayer(EntityPlayerMP player) {
        if (player == null || player.world == null || player.world.isRemote
                || player.openContainer == null
                || player.openContainer == player.inventoryContainer) {
            if (player != null) {
                synchronized (PLAYER_OBSERVATIONS) {
                    PLAYER_OBSERVATIONS.remove(player);
                }
            }
            return;
        }
        Container container = player.openContainer;
        if (!isAugmentContainer(container)) {
            synchronized (PLAYER_OBSERVATIONS) {
                PLAYER_OBSERVATIONS.remove(player);
            }
            return;
        }
        Object candidate = findAugmentable(container);
        if (!(candidate instanceof IAugmentable)) {
            synchronized (PLAYER_OBSERVATIONS) {
                PLAYER_OBSERVATIONS.remove(player);
            }
            return;
        }

        IAugmentable tile = (IAugmentable) candidate;
        PlayerObservation current = PlayerObservation.capture(container, tile, player);
        PlayerObservation previous;
        synchronized (PLAYER_OBSERVATIONS) {
            previous = PLAYER_OBSERVATIONS.put(player, current);
        }
        if (previous == null || previous.container != container || previous.tile != tile
                || !previous.changed(current)
                || isPlayerPending(player) || isTilePending(tile)) {
            return;
        }
        queue(player, container, tile, previous.removedLevel(current),
                PlayerInventorySnapshot.take(player), previous.inventoryBefore,
                previous.hasRemoval(current));
    }

    /**
     * Fallback for SlotAugment implementations which do not invoke the
     * container synchronization hook for a removal. The slot callback runs
     * after the stack has been removed, so the same safe close/reopen
     * transaction can be used without relying on an obfuscated slotClick name.
     */
    public static void observeSlotMutation(IAugmentable tile, int removedLevel) {
        if (!(tile instanceof TileEntity)) {
            return;
        }
        World world = ((TileEntity) tile).getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        EntityPlayerMP player = findOpenPlayer(tile);
        if (player == null || player.openContainer == player.inventoryContainer
                || isPlayerPending(player)) {
            return;
        }
        Container container = player.openContainer;
        PlayerInventorySnapshot inventoryAfter = PlayerInventorySnapshot.take(player);
        PlayerInventorySnapshot inventoryBefore;
        synchronized (PRE_CLICK_INVENTORIES) {
            inventoryBefore = PRE_CLICK_INVENTORIES.get(container);
        }
        if (inventoryBefore == null) {
            inventoryBefore = getObservedInventoryBefore(player, container, tile);
        }
        if (inventoryBefore == null) {
            synchronized (CONTAINER_SNAPSHOTS) {
                ContainerSnapshot snapshot = CONTAINER_SNAPSHOTS.get(container);
                if (snapshot != null) {
                    inventoryBefore = snapshot.inventoryBefore;
                }
            }
        }
        if (inventoryBefore == null) {
            // This is only a last-resort fallback for a container that was
            // created before the observer saw it. Normal slot clicks have a
            // precise PRE_CLICK snapshot; keeping this fallback preserves the
            // existing non-GUI removal path without inventing a new order.
            inventoryBefore = inventoryAfter;
        }
        queue(player, container, tile, removedLevel, inventoryAfter,
                inventoryBefore, true);
    }

    private static PlayerInventorySnapshot getObservedInventoryBefore(
            EntityPlayerMP player, Container container, IAugmentable tile) {
        synchronized (PLAYER_OBSERVATIONS) {
            PlayerObservation observation = PLAYER_OBSERVATIONS.get(player);
            if (observation != null && observation.container == container
                    && observation.tile == tile) {
                return observation.inventoryBefore;
            }
        }
        return null;
    }

    private static EntityPlayerMP findOpenPlayer(Container container, IAugmentable tile) {
        if (!(tile instanceof TileEntity)) {
            return null;
        }
        World world = ((TileEntity) tile).getWorld();
        if (world == null) {
            return null;
        }
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP && player.openContainer == container) {
                return (EntityPlayerMP) player;
            }
        }
        return null;
    }

    private static EntityPlayerMP findOpenPlayer(IAugmentable tile) {
        if (!(tile instanceof TileEntity)) {
            return null;
        }
        World world = ((TileEntity) tile).getWorld();
        if (world == null) {
            return null;
        }
        for (EntityPlayer player : world.playerEntities) {
            if (!(player instanceof EntityPlayerMP)
                    || player.openContainer == null
                    || player.openContainer == player.inventoryContainer) {
                continue;
            }
            Container container = player.openContainer;
            if (findAugmentable(container) == tile
                    || ThermalUpgradeContainerTracker.contains(container, tile)) {
                return (EntityPlayerMP) player;
            }
        }
        return null;
    }

    /** Prevents a second click from being processed before the first GUI transaction reopens. */
    public static boolean isPlayerPending(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP)) {
            return false;
        }
        synchronized (PENDING) {
            return PENDING.containsKey((EntityPlayerMP) player);
        }
    }

    private static void queue(final EntityPlayerMP player, final Container oldContainer,
                              final IAugmentable tile, final int removedLevel,
                              final PlayerInventorySnapshot inventory) {
        queue(player, oldContainer, tile, removedLevel, inventory, null,
                removedLevel >= 0);
    }

    private static void queue(final EntityPlayerMP player, final Container oldContainer,
                              final IAugmentable tile, final int removedLevel,
                              final PlayerInventorySnapshot inventory,
                              final PlayerInventorySnapshot inventoryBefore) {
        queue(player, oldContainer, tile, removedLevel, inventory, inventoryBefore,
                removedLevel >= 0);
    }

    private static void queue(final EntityPlayerMP player, final Container oldContainer,
                              final IAugmentable tile, final int removedLevel,
                              final PlayerInventorySnapshot inventory,
                              final PlayerInventorySnapshot inventoryBefore,
                              final boolean removal) {
        ItemStack quickRemoved = takeQuickRemoval(player);
        boolean quickMove = quickRemoved != null && !quickRemoved.isEmpty();
        final Pending pending;
        synchronized (PENDING) {
            Pending previous = PENDING.get(player);
            if (previous != null) {
                if (previous.tile == tile && removedLevel >= 0) {
                    previous.removedLevel = previous.removedLevel < 0
                            ? removedLevel : Math.min(previous.removedLevel, removedLevel);
                }
                if (inventory != null) {
                    previous.inventory = inventory;
                }
                previous.removal |= removal || quickMove;
                previous.quickMove |= quickMove;
                if (previous.inventoryBefore == null && inventoryBefore != null) {
                    previous.inventoryBefore = inventoryBefore;
                }
                if (quickRemoved != null && !quickRemoved.isEmpty()) {
                    previous.quickRemoved = quickRemoved.copy();
                }
                return;
            }
            pending = new Pending(player, oldContainer, tile, removedLevel,
                    inventory, inventoryBefore, removal || quickMove, quickMove,
                    quickRemoved);
            PENDING.put(player, pending);
        }
        try {
            if (player.getServer() != null) {
                player.getServer().addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        process(pending);
                    }
                });
            } else {
                process(pending);
            }
        } catch (Throwable ignored) {
            process(pending);
        }
    }

    private static void process(Pending pending) {
        EntityPlayerMP player = pending.player;
        if (player == null || !player.isEntityAlive()) {
            completePending(pending);
            return;
        }

        // SlotAugment can notify us in the middle of Container.slotClick. The
        // cursor and inventory snapshot taken there is intentionally not used:
        // use the completed click state immediately before closing the old
        // container, otherwise a stack can be restored at its pre-click count.
        pending.inventory = PlayerInventorySnapshot.take(player);

        boolean reopen = player.openContainer == pending.oldContainer;
        if (reopen) {
            // Never close the old container with a non-empty cursor. In 1.12.2
            // that can drop the cursor or merge it into the container twice.
            player.inventory.setItemStack(ItemStack.EMPTY);
            player.closeContainer();
            // A removal click must not inherit any inventory movement caused
            // by the old container (especially quick-move handling). Restore
            // the exact pre-click slots, then return cascade-removal items in
            // a deterministic first-empty-slot order. The post-click cursor
            // is restored separately below.
            if (pending.removal) {
                PlayerInventorySnapshot baseline = getRemovalInventory(pending);
                if (baseline != null) {
                    baseline.restoreSlots(player);
                }
            }
            player.inventory.setItemStack(ItemStack.EMPTY);
        }

        List<ItemStack> returnedStacks;
        ThermalUpgradeSlotLogic.beginReturnTransaction(player);
        try {
            if (pending.quickMove && pending.quickRemoved != null
                    && !pending.quickRemoved.isEmpty()
                    && pending.tile instanceof TileEntity) {
                ThermalUpgradeSlotLogic.returnStackToPlayerOrDrop(
                        (TileEntity) pending.tile, pending.quickRemoved);
            }
            // All mutations, including installations detected by the
            // fallback observers, use the same final-state reconciliation.
            // This also removes invalid dependent kits after the old
            // container has closed and the inventory snapshot is restored.
            ThermalUpgradeSlotLogic.reconcileAfterMutation(
                    pending.tile, pending.removedLevel);
            // This is the only point at which the real backing array is resized.
            // Keep the deterministic return transaction active because exact
            // shrinking can also evict an item from an old high-index slot.
            // Those items must use the same fixed-slot return path.
            ThermalUpgradeGuiRestart.normalizeAugmentSlotsForTransition(pending.tile);
        } finally {
            returnedStacks = ThermalUpgradeSlotLogic.detachReturnTransaction();
        }
        ThermalUpgradeGuiRestart.refreshTileState(pending.tile);
        if (pending.tile instanceof TileEntity) {
            ((TileEntity) pending.tile).markDirty();
        }
        notifyBlock((TileEntity) pending.tile);

        if (reopen && player.isEntityAlive()) {
            // Reopen on the next server tick. Opening immediately from the
            // slotClick RETURN callback can race the close-window packet and
            // make the carried stack appear as a dropped/duplicated item.
            // Keep the window closed for two complete server ticks. The first
            // tick lets the client consume SPacketCloseWindow and the state
            // update; the second guarantees that the replacement container is
            // created from the downgraded level instead of the old 9-slot
            // client tile. Without this boundary the server sends a 6-slot
            // window list to a client container that still has 9 augment
            // slots, which makes the player's inventory appear to move by
            // the number of removed augment slots and leaves fake slots in
            // the GUI.
            pending.reopenNotBeforeTick = player.world.getTotalWorldTime() + 2L;
            scheduleReopen(pending, returnedStacks);
            return;
        }
        restoreInventoryAndReturnedStacks(pending, returnedStacks);
        restoreCursorAndSync(pending);
        completePending(pending);
    }

    private static void scheduleReopen(final Pending pending,
                                       final List<ItemStack> returnedStacks) {
        Runnable task = new Runnable() {
            @Override
            public void run() {
                reopenAfterMutation(pending, returnedStacks);
            }
        };
        try {
            if (pending.player.getServer() != null) {
                pending.player.getServer().addScheduledTask(task);
            } else {
                task.run();
            }
        } catch (Throwable ignored) {
            task.run();
        }
    }

    private static void reopenAfterMutation(Pending pending,
                                            List<ItemStack> returnedStacks) {
        EntityPlayerMP player = pending.player;
        if (player == null || !player.isEntityAlive()) {
            completePending(pending);
            return;
        }
        if (pending.reopenNotBeforeTick > 0L
                && player.world.getTotalWorldTime() < pending.reopenNotBeforeTick) {
            scheduleReopen(pending, returnedStacks);
            return;
        }
        if (player.openContainer != player.inventoryContainer) {
            // Do not close an unrelated container opened by the player while
            // the restart was waiting. Restore the cursor and finish safely.
            restoreInventoryAndReturnedStacks(pending, returnedStacks);
            restoreCursorAndSync(pending);
            completePending(pending);
            return;
        }

        // The old GUI is closed at this point. Re-submit the block state as a
        // simulated break/place refresh before constructing the replacement
        // Thermal container, so both the client model and the real augment
        // slot array are rebuilt from the downgraded level.
        IAugmentable reopenedTile = pending.removal || pending.removedLevel >= 0
                ? simulateBreakAndPlaceRefresh(pending.tile, player)
                : pending.tile;
        openGui(reopenedTile == null ? pending.tile : reopenedTile, player);
        // The replacement Container is now built from the final augment
        // array. Restore the exact pre-click inventory after that boundary,
        // then place evicted kits into genuinely empty slots.
        restoreInventoryAndReturnedStacks(pending, returnedStacks);
        restoreCursorAndSync(pending);
        completePending(pending);
    }

    private static void restoreInventoryAndReturnedStacks(
            Pending pending, List<ItemStack> returnedStacks) {
        if (pending == null || pending.player == null) {
            return;
        }
        if (pending.removal) {
            PlayerInventorySnapshot baseline = getRemovalInventory(pending);
            if (baseline != null) {
                baseline.restoreSlots(pending.player);
            }
        }
        ThermalUpgradeSlotLogic.flushReturnedStacks(
                pending.player, returnedStacks);
    }

    private static void restoreCursorAndSync(Pending pending) {
        EntityPlayerMP player = pending.player;
        pending.inventory.restoreCursor(player);
        player.inventory.markDirty();
        player.updateHeldItem();
        if (player.openContainer != null) {
            player.openContainer.detectAndSendChanges();
            player.sendContainerToPlayer(player.openContainer);
        }
    }

    private static void completePending(Pending pending) {
        if (pending == null) {
            return;
        }
        clearPreClickInventory(pending.oldContainer);
        clearQuickRemoval(pending.player);
        synchronized (PENDING) {
            if (PENDING.get(pending.player) == pending) {
                PENDING.remove(pending.player);
            }
        }
    }

    private static void clearPreClickInventory(Container container) {
        if (container == null) {
            return;
        }
        synchronized (PRE_CLICK_INVENTORIES) {
            PRE_CLICK_INVENTORIES.remove(container);
        }
    }

    private static PlayerInventorySnapshot getRemovalInventory(Pending pending) {
        if (pending == null) {
            return null;
        }
        if (pending.inventoryBefore != null) {
            return pending.inventoryBefore;
        }
        synchronized (PRE_CLICK_INVENTORIES) {
            return PRE_CLICK_INVENTORIES.get(pending.oldContainer);
        }
    }

    private static void recordQuickRemoval(EntityPlayerMP player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return;
        }
        synchronized (QUICK_REMOVALS) {
            QUICK_REMOVALS.put(player, stack.copy());
        }
    }

    private static ItemStack peekQuickRemoval(EntityPlayerMP player) {
        synchronized (QUICK_REMOVALS) {
            ItemStack stack = QUICK_REMOVALS.get(player);
            return stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }

    private static ItemStack takeQuickRemoval(EntityPlayerMP player) {
        synchronized (QUICK_REMOVALS) {
            ItemStack stack = QUICK_REMOVALS.remove(player);
            return stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }

    private static void clearQuickRemoval(EntityPlayerMP player) {
        synchronized (QUICK_REMOVALS) {
            QUICK_REMOVALS.remove(player);
        }
    }


    private static void notifyBlock(TileEntity tile) {
        if (tile == null) {
            return;
        }
        World world = tile.getWorld();
        BlockPos pos = tile.getPos();
        if (world == null || pos == null || world.isRemote) {
            return;
        }
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
        world.markBlockRangeForRenderUpdate(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX(), pos.getY(), pos.getZ());
    }

    private static IAugmentable simulateBreakAndPlaceRefresh(IAugmentable tile,
                                                              EntityPlayerMP player) {
        if (!(tile instanceof TileEntity)) {
            return tile;
        }
        TileEntity oldTile = (TileEntity) tile;
        World world = oldTile.getWorld();
        BlockPos pos = oldTile.getPos();
        if (world == null || pos == null || world.isRemote) {
            return tile;
        }

        IBlockState oldState = world.getBlockState(pos);
        ThermalUpgradeGuiRestart.normalizeAugmentSlotsForTransition(
                (IAugmentable) oldTile);
        NBTTagCompound tileData = new NBTTagCompound();
        oldTile.writeToNBT(tileData);

        // Match the Crescent Hammer lifecycle through CoFH's actual API:
        // Thermal's BlockTEBase delegates to IDismantleable, which invokes
        // blockDismantled(), removes the block, and creates the same item
        // stack that the wrench would hand back to the player. Use the
        // returned stack for the placement callback, but do not spawn it or
        // put it in the player's inventory during this internal refresh.
        ItemStack placementStack = ItemStack.EMPTY;
        boolean dismantled = false;
        if (oldState.getBlock() instanceof IDismantleable) {
            try {
                java.util.ArrayList<ItemStack> dismantledStacks =
                        ((IDismantleable) oldState.getBlock()).dismantleBlock(
                                world, pos, oldState, player, true);
                dismantled = true;
                if (dismantledStacks != null) {
                    for (ItemStack stack : dismantledStacks) {
                        if (stack != null && !stack.isEmpty()) {
                            placementStack = stack.copy();
                            break;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // If a non-Thermal IDismantleable implementation refuses the
                // internal operation, retain the previous safe removal path.
            }
        }
        // IDismantleable implementations are not consistent about whether
        // dismantleBlock() also removes the block when it is used as an
        // internal refresh. Always clear the old block after taking its
        // placement stack. This guarantees that setBlockState() creates a
        // fresh TileEntity instead of reopening the old nine-slot instance.
        world.setBlockToAir(pos);
        // The dismantle API may return successfully while retaining the old
        // TileEntity when it is used as an internal refresh. Remove both the
        // block and its tile explicitly so the following placement creates a
        // new backing augment array for the downgraded level.
        world.removeTileEntity(pos);
        world.setBlockState(pos, oldState, 3);
        TileEntity newTile = world.getTileEntity(pos);
        if (newTile == null) {
            newTile = oldTile;
            newTile.setWorld(world);
            newTile.setPos(pos);
            world.setTileEntity(pos, newTile);
        }
        newTile.setWorld(world);
        newTile.setPos(pos);
        newTile.readFromNBT(tileData);
        world.setTileEntity(pos, newTile);

        // ItemBlock placement calls this after the new TileEntity has been
        // installed. Invoke the same block callback so ownership and other
        // placement-time Thermal state follow the real wrench workflow.
        oldState.getBlock().onBlockPlacedBy(world, pos, oldState, player,
                placementStack);

        if (newTile instanceof IAugmentable) {
            ThermalUpgradeGuiRestart.normalizeAugmentSlotsForTransition(
                    (IAugmentable) newTile);
        }
        world.notifyBlockUpdate(pos, oldState, oldState, 3);
        world.markBlockRangeForRenderUpdate(
                pos.getX(), pos.getY(), pos.getZ(),
                pos.getX(), pos.getY(), pos.getZ());
        world.updateComparatorOutputLevel(pos, oldState.getBlock());
        newTile.markDirty();
        if (newTile instanceof TileCore) {
            TileCore core = (TileCore) newTile;
            core.callBlockUpdate();
            core.sendTilePacket(net.minecraftforge.fml.relauncher.Side.CLIENT);
        }
        if (player != null && player.connection != null) {
            player.connection.sendPacket(
                    new net.minecraft.network.play.server.SPacketBlockChange(world, pos));
        }
        return newTile instanceof IAugmentable
                ? (IAugmentable) newTile : tile;
    }

    private static boolean openGui(Object tile, EntityPlayer player) {
        for (Method method : allMethods(tile.getClass())) {
            if (!method.getName().equals("openGui") || Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length != 1 || !parameters[0].isAssignableFrom(player.getClass())) {
                continue;
            }
            try {
                method.setAccessible(true);
                method.invoke(tile, player);
                return true;
            } catch (Throwable ignored) {
                // Try the normal Thermal block activation below.
            }
        }
        if (openThermalGui(tile, player)) {
            return true;
        }
        return openViaBlockActivation(tile, player);
    }

    /** Opens the machine exactly as a player right-clicking the placed block. */
    private static boolean openViaBlockActivation(Object tile, EntityPlayer player) {
        if (!(tile instanceof TileEntity) || player == null) {
            return false;
        }
        TileEntity tileEntity = (TileEntity) tile;
        World world = tileEntity.getWorld();
        BlockPos pos = tileEntity.getPos();
        if (world == null || pos == null || world.isRemote) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        int selected = player.inventory.currentItem;
        ItemStack held = selected >= 0 && selected < player.inventory.mainInventory.size()
                ? player.inventory.mainInventory.get(selected) : ItemStack.EMPTY;
        ItemStack preserved = held == null || held.isEmpty() ? ItemStack.EMPTY : held.copy();
        if (selected >= 0 && selected < player.inventory.mainInventory.size()) {
            player.inventory.mainInventory.set(selected, ItemStack.EMPTY);
        }
        try {
            return state.getBlock().onBlockActivated(
                    world, pos, state, player,
                    net.minecraft.util.EnumHand.MAIN_HAND,
                    net.minecraft.util.EnumFacing.UP,
                    0.5F, 0.5F, 0.5F);
        } finally {
            if (selected >= 0 && selected < player.inventory.mainInventory.size()) {
                player.inventory.mainInventory.set(selected, preserved);
            }
        }
    }

    /** Reopens Thermal's machine GUI through its normal Forge GUI handler. */
    private static boolean openThermalGui(Object tile, EntityPlayer player) {
        if (!(tile instanceof TileEntity) || player == null) {
            return false;
        }
        try {
            Object mod = findThermalMod();
            Integer guiId = findThermalMachineGuiId();
            if (mod == null || guiId == null) {
                return false;
            }
            TileEntity tileEntity = (TileEntity) tile;
            BlockPos pos = tileEntity.getPos();
            World world = tileEntity.getWorld();
            Method openGui = EntityPlayer.class.getMethod(
                    "openGui", Object.class, int.class, World.class,
                    int.class, int.class, int.class);
            openGui.invoke(player, mod, guiId.intValue(), world,
                    pos.getX(), pos.getY(), pos.getZ());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object findThermalMod() {
        try {
            Class<?> modClass = Class.forName(
                    "cofh.thermalexpansion.ThermalExpansion");
            for (Class<?> type = modClass; type != null; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                            || !modClass.isAssignableFrom(field.getType())) {
                        continue;
                    }
                    field.setAccessible(true);
                    Object value = field.get(null);
                    if (value != null) {
                        return value;
                    }
                }
            }

            // Some legacy builds expose the mod only through Forge's indexed
            // mod list instead of a public singleton field.
            Class<?> loaderClass = Class.forName("net.minecraftforge.fml.common.Loader");
            Object loader = loaderClass.getMethod("instance").invoke(null);
            Object indexed = loaderClass.getMethod("getIndexedModList").invoke(loader);
            if (indexed instanceof Map) {
                Object container = ((Map<?, ?>) indexed).get("thermalexpansion");
                if (container != null) {
                    for (Method method : container.getClass().getMethods()) {
                        if (method.getName().equals("getMod")
                                && method.getParameterTypes().length == 0) {
                            return method.invoke(container);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // The optional fallback is only used when Thermal is present.
        }
        return null;
    }

    private static Integer findThermalMachineGuiId() {
        try {
            Class<?> handlerClass = Class.forName(
                    "cofh.thermalexpansion.gui.GuiHandler");
            for (Class<?> type = handlerClass; type != null; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    String name = field.getName().toUpperCase(java.util.Locale.ROOT);
                    if (!Modifier.isStatic(field.getModifiers())
                            || (!field.getType().equals(Integer.TYPE)
                            && !field.getType().equals(Integer.class))
                            || !name.contains("MACHINE")
                            || !name.contains("GUI")) {
                        continue;
                    }
                    field.setAccessible(true);
                    return ((Number) field.get(null)).intValue();
                }
            }
            // Thermal Expansion 1.12's machine handler uses GUI id 0 when
            // the constant is not exposed by the particular legacy build.
            return Integer.valueOf(0);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isAugmentContainer(Container container) {
        if (container.getClass().getName().contains("ContainerTileAugmentable")) {
            return true;
        }
        for (Slot slot : container.inventorySlots) {
            if (slot != null && slot.getClass().getName().contains("SlotAugment")) {
                return true;
            }
        }
        return false;
    }

    private static Object findAugmentable(Container container) {
        Object candidate = findTrackedAugmentable(container);
        if (candidate != null) {
            return candidate;
        }
        candidate = extractAugmentable(container);
        if (candidate != null) {
            return candidate;
        }
        for (Slot slot : container.inventorySlots) {
            candidate = extractAugmentable(slot);
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }

    private static Object findTrackedAugmentable(Container container) {
        try {
            Class<?> tracker = Class.forName(
                    "com.arcanecore.thermal.ThermalUpgradeContainerTracker");
            for (Method method : allMethods(tracker)) {
                if (!Modifier.isStatic(method.getModifiers())
                        || method.getParameterTypes().length != 1
                        || !method.getParameterTypes()[0].isAssignableFrom(container.getClass())) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    Object value = method.invoke(null, container);
                    if (hasAugmentContract(value)) {
                        return value;
                    }
                } catch (Throwable ignored) {
                    // Try the next tracker accessor.
                }
            }
        } catch (Throwable ignored) {
            // Reflection fallback below handles legacy containers.
        }
        return null;
    }

    private static Object extractAugmentable(Object owner) {
        if (owner == null) {
            return null;
        }
        if (hasAugmentContract(owner)) {
            return owner;
        }
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || field.getType().isPrimitive()) {
                    continue;
                }
                String name = field.getName().toLowerCase();
                String fieldType = field.getType().getName().toLowerCase();
                if (!name.contains("tile") && !name.contains("augment")
                        && !fieldType.contains("tileaugmentable")
                        && !fieldType.contains("iaugmentable")) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (hasAugmentContract(value)) {
                        return value;
                    }
                } catch (Throwable ignored) {
                    // Try the next field.
                }
            }
        }
        return null;
    }

    private static boolean hasAugmentContract(Object value) {
        if (value == null) {
            return false;
        }
        boolean slots = false;
        boolean level = false;
        for (Method method : allMethods(value.getClass())) {
            if (method.getName().equals("getAugmentSlots") && method.getParameterTypes().length == 0) {
                slots = true;
            } else if (method.getName().equals("setLevel") && method.getParameterTypes().length == 1
                    && (method.getParameterTypes()[0] == int.class
                    || method.getParameterTypes()[0] == Integer.class)) {
                level = true;
            }
        }
        return slots && level;
    }

    private static List<Method> allMethods(Class<?> type) {
        List<Method> methods = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                methods.add(method);
            }
        }
        for (Method method : type.getMethods()) {
            if (!methods.contains(method)) {
                methods.add(method);
            }
        }
        return methods;
    }

    private static final class Pending {
        private final EntityPlayerMP player;
        private final Container oldContainer;
        private final IAugmentable tile;
        private int removedLevel;
        private PlayerInventorySnapshot inventory;
        private PlayerInventorySnapshot inventoryBefore;
        private boolean removal;
        private boolean quickMove;
        private ItemStack quickRemoved;
        private long reopenNotBeforeTick;

        private Pending(EntityPlayerMP player, Container oldContainer,
                        IAugmentable tile, int removedLevel,
                        PlayerInventorySnapshot inventory,
                        PlayerInventorySnapshot inventoryBefore,
                        boolean removal, boolean quickMove,
                        ItemStack quickRemoved) {
            this.player = player;
            this.oldContainer = oldContainer;
            this.tile = tile;
            this.removedLevel = removedLevel;
            this.inventory = inventory;
            this.inventoryBefore = inventoryBefore;
            this.removal = removal;
            this.quickMove = quickMove;
            this.quickRemoved = quickRemoved == null || quickRemoved.isEmpty()
                    ? ItemStack.EMPTY : quickRemoved.copy();
            this.reopenNotBeforeTick = 0L;
        }
    }

    private static final class ClickSnapshot {
        private static final ThreadLocal<Map<Slot, ItemStack>> BEFORE = new ThreadLocal<>();
        private final Map<Slot, ItemStack> before;
        private final PlayerInventorySnapshot inventoryBefore;

        private ClickSnapshot(Map<Slot, ItemStack> before,
                              PlayerInventorySnapshot inventoryBefore) {
            this.before = before;
            this.inventoryBefore = inventoryBefore;
        }

        private static void remember(Container container, EntityPlayer player) {
            Map<Slot, ItemStack> before = new IdentityHashMap<>();
            for (Slot slot : container.inventorySlots) {
                if (slot != null && slot.getClass().getName().contains("SlotAugment")) {
                    before.put(slot, copy(slot.getStack()));
                }
            }
            BEFORE.set(before);
            if (player instanceof EntityPlayerMP) {
                BEFORE_INVENTORY.set(PlayerInventorySnapshot.take((EntityPlayerMP) player));
            } else {
                BEFORE_INVENTORY.remove();
            }
        }

        private static ClickSnapshot take() {
            Map<Slot, ItemStack> before = BEFORE.get();
            PlayerInventorySnapshot inventoryBefore = BEFORE_INVENTORY.get();
            BEFORE.remove();
            BEFORE_INVENTORY.remove();
            return new ClickSnapshot(before == null
                    ? new IdentityHashMap<Slot, ItemStack>() : before,
                    inventoryBefore);
        }

        private static void clear() {
            BEFORE.remove();
            BEFORE_INVENTORY.remove();
        }

        private PlayerInventorySnapshot inventoryBefore() {
            return inventoryBefore;
        }

        private static final ThreadLocal<PlayerInventorySnapshot> BEFORE_INVENTORY =
                new ThreadLocal<>();

        private boolean changed() {
            for (Map.Entry<Slot, ItemStack> entry : before.entrySet()) {
                if (!same(entry.getValue(), entry.getKey().getStack())) {
                    return true;
                }
            }
            return false;
        }

        private boolean hasRemoval() {
            for (Map.Entry<Slot, ItemStack> entry : before.entrySet()) {
                ItemStack oldStack = entry.getValue();
                ItemStack newStack = entry.getKey().getStack();
                if (oldStack != null && !oldStack.isEmpty()
                        && (newStack == null || newStack.isEmpty())) {
                    return true;
                }
            }
            return false;
        }

        private int removedLevel() {
            int result = -1;
            for (Map.Entry<Slot, ItemStack> entry : before.entrySet()) {
                ItemStack oldStack = entry.getValue();
                ItemStack newStack = entry.getKey().getStack();
                if (oldStack == null || oldStack.isEmpty()
                        || newStack != null && !newStack.isEmpty()
                        || same(oldStack, newStack)) {
                    continue;
                }
                int level = ThermalUpgradeSlotLogic.getUpgradeLevel(oldStack);
                if (level >= 0) {
                    result = result < 0 ? level : Math.min(result, level);
                }
            }
            return result;
        }

        private static boolean same(ItemStack first, ItemStack second) {
            boolean firstEmpty = first == null || first.isEmpty();
            boolean secondEmpty = second == null || second.isEmpty();
            if (firstEmpty || secondEmpty) {
                return firstEmpty && secondEmpty;
            }
            return first.getItem() == second.getItem()
                    && first.getItemDamage() == second.getItemDamage()
                    && first.getCount() == second.getCount()
                    && ItemStack.areItemStackTagsEqual(first, second);
        }
    }

    private static ItemStack copy(ItemStack stack) {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    private static final class ContainerSnapshot {
        private final Map<Slot, ItemStack> slots;
        private final PlayerInventorySnapshot inventoryBefore;

        private ContainerSnapshot(Map<Slot, ItemStack> slots,
                                  PlayerInventorySnapshot inventoryBefore) {
            this.slots = slots;
            this.inventoryBefore = inventoryBefore;
        }

        private static ContainerSnapshot capture(Container container) {
            return capture(container, null);
        }

        private static ContainerSnapshot capture(Container container,
                                                  EntityPlayerMP player) {
            Map<Slot, ItemStack> slots = new IdentityHashMap<>();
            for (Slot slot : container.inventorySlots) {
                if (slot != null && slot.getClass().getName().contains("SlotAugment")) {
                    slots.put(slot, copy(slot.getStack()));
                }
            }
            return new ContainerSnapshot(slots,
                    player == null ? null : PlayerInventorySnapshot.take(player));
        }

        private boolean hasRemoval(ContainerSnapshot current) {
            for (Map.Entry<Slot, ItemStack> entry : slots.entrySet()) {
                ItemStack before = entry.getValue();
                ItemStack after = current.slots.get(entry.getKey());
                if (before != null && !before.isEmpty()
                        && (after == null || after.isEmpty())) {
                    return true;
                }
            }
            return false;
        }

        private boolean changed(ContainerSnapshot current) {
            for (Map.Entry<Slot, ItemStack> entry : slots.entrySet()) {
                if (!ClickSnapshot.same(entry.getValue(), current.slots.get(entry.getKey()))) {
                    return true;
                }
            }
            return false;
        }

        private int removedLevel(ContainerSnapshot current) {
            int result = -1;
            for (Map.Entry<Slot, ItemStack> entry : slots.entrySet()) {
                ItemStack before = entry.getValue();
                ItemStack after = current.slots.get(entry.getKey());
                if (before == null || before.isEmpty()
                        || after != null && !after.isEmpty()
                        || ClickSnapshot.same(before, after)) {
                    continue;
                }
                int level = ThermalUpgradeSlotLogic.getUpgradeLevel(before);
                if (level >= 0) {
                    result = result < 0 ? level : Math.min(result, level);
                }
            }
            return result;
        }
    }

    /** A player-level observation that does not depend on any Mixin method name. */
    private static final class PlayerObservation {
        private final Container container;
        private final IAugmentable tile;
        private final Map<Slot, ItemStack> slots;
        private final int level;
        private final int backingSlotCount;
        private final int logicalSlotCount;
        private final PlayerInventorySnapshot inventoryBefore;

        private PlayerObservation(Container container, IAugmentable tile,
                                  Map<Slot, ItemStack> slots, int level,
                                  int backingSlotCount, int logicalSlotCount,
                                  PlayerInventorySnapshot inventoryBefore) {
            this.container = container;
            this.tile = tile;
            this.slots = slots;
            this.level = level;
            this.backingSlotCount = backingSlotCount;
            this.logicalSlotCount = logicalSlotCount;
            this.inventoryBefore = inventoryBefore;
        }

        private static PlayerObservation capture(Container container, IAugmentable tile) {
            return capture(container, tile, null);
        }

        private static PlayerObservation capture(Container container, IAugmentable tile,
                                                 EntityPlayerMP player) {
            Map<Slot, ItemStack> slots = new IdentityHashMap<>();
            for (Slot slot : container.inventorySlots) {
                if (slot != null && slot.getClass().getName().contains("SlotAugment")) {
                    slots.put(slot, copy(slot.getStack()));
                }
            }
            ItemStack[] augmentSlots = tile.getAugmentSlots();
            int level = tile instanceof cofh.api.tileentity.IUpgradeable
                    ? ((cofh.api.tileentity.IUpgradeable) tile).getLevel() : -1;
            return new PlayerObservation(container, tile, slots, level,
                    augmentSlots == null ? -1 : augmentSlots.length,
                    ThermalUpgradeSlotLogic.getLogicalSlotCount(tile),
                    player == null ? null : PlayerInventorySnapshot.take(player));
        }

        private boolean hasRemoval(PlayerObservation current) {
            for (Map.Entry<Slot, ItemStack> entry : slots.entrySet()) {
                ItemStack before = entry.getValue();
                ItemStack after = current.slots.get(entry.getKey());
                if (before != null && !before.isEmpty()
                        && (after == null || after.isEmpty())) {
                    return true;
                }
            }
            return false;
        }

        private boolean changed(PlayerObservation current) {
            if (level != current.level
                    || backingSlotCount != current.backingSlotCount
                    || logicalSlotCount != current.logicalSlotCount
                    || slots.size() != current.slots.size()) {
                return true;
            }
            for (Map.Entry<Slot, ItemStack> entry : slots.entrySet()) {
                if (!ClickSnapshot.same(entry.getValue(), current.slots.get(entry.getKey()))) {
                    return true;
                }
            }
            return false;
        }

        private int removedLevel(PlayerObservation current) {
            int result = -1;
            for (Map.Entry<Slot, ItemStack> entry : slots.entrySet()) {
                ItemStack before = entry.getValue();
                ItemStack after = current.slots.get(entry.getKey());
                if (before == null || before.isEmpty()
                        || after != null && !after.isEmpty()
                        || ClickSnapshot.same(before, after)) {
                    continue;
                }
                int removed = ThermalUpgradeSlotLogic.getUpgradeLevel(before);
                if (removed >= 0) {
                    result = result < 0 ? removed : Math.min(result, removed);
                }
            }
            return result;
        }
    }

    private static final class PlayerInventorySnapshot {
        private final List<ItemStack> main;
        private final List<ItemStack> armor;
        private final List<ItemStack> offHand;
        private final ItemStack cursor;
        private final int currentItem;

        private PlayerInventorySnapshot(List<ItemStack> main, List<ItemStack> armor,
                                        List<ItemStack> offHand, ItemStack cursor,
                                        int currentItem) {
            this.main = main;
            this.armor = armor;
            this.offHand = offHand;
            this.cursor = cursor;
            this.currentItem = currentItem;
        }

        private static PlayerInventorySnapshot take(EntityPlayerMP player) {
            return new PlayerInventorySnapshot(
                    copyList(player.inventory.mainInventory),
                    copyList(player.inventory.armorInventory),
                    copyList(player.inventory.offHandInventory),
                    copy(player.inventory.getItemStack()),
                    player.inventory.currentItem);
        }

        private void restoreSlots(EntityPlayerMP player) {
            restoreList(player.inventory.mainInventory, main);
            restoreList(player.inventory.armorInventory, armor);
            restoreList(player.inventory.offHandInventory, offHand);
            player.inventory.currentItem = currentItem;
        }

        private void restoreCursor(EntityPlayerMP player) {
            player.inventory.setItemStack(copy(cursor));
        }

        private static List<ItemStack> copyList(List<ItemStack> source) {
            List<ItemStack> result = new ArrayList<>();
            for (ItemStack stack : source) {
                result.add(copy(stack));
            }
            return result;
        }

        private static void restoreList(List<ItemStack> target, List<ItemStack> source) {
            int count = Math.min(target.size(), source.size());
            for (int i = 0; i < count; i++) {
                target.set(i, copy(source.get(i)));
            }
        }
    }


}
