package com.arcanecore.thermal;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import cofh.api.core.IAugmentable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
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
    private static final Map<EntityPlayerMP, Pending> PENDING = new IdentityHashMap<>();

    private ThermalUpgradeMutationCoordinator() {
    }

    public static void before(Container container, EntityPlayer player) {
        if (container != null && player instanceof EntityPlayerMP && isAugmentContainer(container)) {
            ACTIVE.set(container);
        }
    }

    public static void remember(Container container) {
        if (ACTIVE.get() == container) {
            ClickSnapshot.remember(container);
        }
    }

    public static void after(Container container, EntityPlayer player) {
        Container active = ACTIVE.get();
        ACTIVE.remove();
        if (active != container || !(player instanceof EntityPlayerMP)) {
            return;
        }
        Object candidate = findAugmentable(container);
        if (!(candidate instanceof IAugmentable)) {
            return;
        }
        ClickSnapshot snapshot = ClickSnapshot.take();
        if (!snapshot.changed()) {
            return;
        }
        queue((EntityPlayerMP) player, container, (IAugmentable) candidate,
                snapshot.removedLevel());
    }

    /** Prevents SlotAugment's older per-slot restart path during this click. */
    public static boolean isSlotClickActive() {
        return ACTIVE.get() != null;
    }

    private static void queue(final EntityPlayerMP player, final Container oldContainer,
                              final IAugmentable tile, final int removedLevel) {
        final Pending pending;
        synchronized (PENDING) {
            Pending previous = PENDING.get(player);
            if (previous != null) {
                if (previous.tile == tile && removedLevel >= 0) {
                    previous.removedLevel = previous.removedLevel < 0
                            ? removedLevel : Math.min(previous.removedLevel, removedLevel);
                }
                return;
            }
            pending = new Pending(player, oldContainer, tile, removedLevel);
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
        synchronized (PENDING) {
            PENDING.remove(pending.player);
        }
        EntityPlayerMP player = pending.player;
        if (player == null || !player.isEntityAlive()) {
            return;
        }

        boolean reopen = player.openContainer == pending.oldContainer;
        ItemStack cursor = player.inventory.getItemStack();
        cursor = cursor == null || cursor.isEmpty() ? ItemStack.EMPTY : cursor.copy();
        if (reopen) {
            player.inventory.setItemStack(ItemStack.EMPTY);
            player.closeContainer();
            player.inventory.setItemStack(cursor);
            player.inventory.markDirty();
            player.updateHeldItem();
        }

        if (pending.removedLevel >= 0) {
            ThermalUpgradeSlotLogic.reconcileAfterMutation(
                    pending.tile, pending.removedLevel);
        } else {
            pending.tile.updateAugmentStatus();
        }
        ThermalUpgradeGuiRestart.normalizeAugmentSlotsForTransition(pending.tile);
        ThermalUpgradeGuiRestart.refreshTileState(pending.tile);
        if (pending.tile instanceof TileEntity) {
            ((TileEntity) pending.tile).markDirty();
        }
        notifyBlock((TileEntity) pending.tile);

        if (reopen && player.isEntityAlive() && openGui(pending.tile, player)) {
            player.inventory.setItemStack(cursor);
            if (player.openContainer != null) {
                player.openContainer.detectAndSendChanges();
            }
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
                return false;
            }
        }
        return false;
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
        Object candidate = extractAugmentable(container);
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

        private Pending(EntityPlayerMP player, Container oldContainer,
                        IAugmentable tile, int removedLevel) {
            this.player = player;
            this.oldContainer = oldContainer;
            this.tile = tile;
            this.removedLevel = removedLevel;
        }
    }

    private static final class ClickSnapshot {
        private static final ThreadLocal<Map<Slot, ItemStack>> BEFORE = new ThreadLocal<>();

        private ClickSnapshot() {
        }

        private static void remember(Container container) {
            Map<Slot, ItemStack> before = new IdentityHashMap<>();
            for (Slot slot : container.inventorySlots) {
                if (slot != null && slot.getClass().getName().contains("SlotAugment")) {
                    ItemStack stack = slot.getStack();
                    before.put(slot, stack == null || stack.isEmpty()
                            ? ItemStack.EMPTY : stack.copy());
                }
            }
            BEFORE.set(before);
        }

        private static ClickSnapshot take() {
            return new ClickSnapshot();
        }

        private boolean changed() {
            Map<Slot, ItemStack> before = BEFORE.get();
            if (before == null) {
                return false;
            }
            for (Map.Entry<Slot, ItemStack> entry : before.entrySet()) {
                if (!same(entry.getValue(), entry.getKey().getStack())) {
                    return true;
                }
            }
            return false;
        }

        private int removedLevel() {
            Map<Slot, ItemStack> before = BEFORE.get();
            int result = -1;
            if (before != null) {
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
            }
            BEFORE.remove();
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
}
