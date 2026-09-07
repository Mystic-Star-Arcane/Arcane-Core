package com.arcanecore.thermal;

import cofh.api.core.IAugmentable;
import cofh.api.item.IUpgradeItem;
import cofh.api.item.IUpgradeItem.UpgradeType;
import cofh.api.tileentity.IUpgradeable;
import cofh.core.block.TileAugmentableSecure;
import cofh.core.init.CoreProps;
import cofh.core.util.helpers.AugmentHelper;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Rules and inventory handling for upgrade items stored in the original augment slots. */
public final class ThermalUpgradeSlotLogic {
    private static final Map<IAugmentable, PendingBaseState> PENDING_BASE_STATES = new WeakHashMap<>();
    private static Method SET_LEVEL_METHOD;
    private static final Map<Class<?>, Method> GET_NUM_AUGMENT_SLOTS_METHODS = new WeakHashMap<>();
    private static final ThreadLocal<ReturnTransaction> RETURN_TRANSACTION = new ThreadLocal<>();

    private ThermalUpgradeSlotLogic() {
    }

    public static PendingBaseState consumePendingBaseState(IAugmentable tile) {
        synchronized (PENDING_BASE_STATES) {
            return PENDING_BASE_STATES.remove(tile);
        }
    }

    private static boolean prepareLevelForUpgrade(IAugmentable tile, int targetLevel) {
        if (!(tile instanceof IUpgradeable) || !(tile instanceof TileAugmentableSecure)) {
            return false;
        }
        int currentLevel = ((IUpgradeable) tile).getLevel();
        if (targetLevel <= currentLevel) {
            return true;
        }
        boolean baseCreative = ((TileAugmentableSecure) tile).isCreative;
        boolean initializedDirectly = false;
        if (tile instanceof IArcaneUpgradeState) {
            ((IArcaneUpgradeState) tile).arcaneCore$initializeUpgradeState(
                    currentLevel, baseCreative);
            initializedDirectly = true;
        } else {
            synchronized (PENDING_BASE_STATES) {
                PENDING_BASE_STATES.put(tile,
                        new PendingBaseState(currentLevel, baseCreative));
            }
        }
        if (setMachineLevel(tile, targetLevel)) {
            return true;
        }
        if (!initializedDirectly) {
            synchronized (PENDING_BASE_STATES) {
                PENDING_BASE_STATES.remove(tile);
            }
        }
        return false;
    }

    private static boolean setMachineLevel(IAugmentable tile, int targetLevel) {
        try {
            if (SET_LEVEL_METHOD == null) {
                SET_LEVEL_METHOD = TileAugmentableSecure.class.getDeclaredMethod("setLevel", int.class);
                SET_LEVEL_METHOD.setAccessible(true);
            }
            return Boolean.TRUE.equals(SET_LEVEL_METHOD.invoke(tile, targetLevel));
        } catch (Throwable error) {
            return false;
        }
    }

    static boolean setMachineLevelForGuiRestart(IAugmentable tile, int targetLevel) {
        return setMachineLevel(tile, targetLevel);
    }

    /**
     * Returns the number of slots configured by Thermal Expansion for this
     * concrete machine type and its current level. The machine and dynamo
     * classes use different common.cfg categories, so this must be resolved
     * against the concrete class instead of using a fixed slot progression.
     */
    public static int getLogicalSlotCount(IAugmentable tile) {
        if (tile == null) {
            return 0;
        }
        ItemStack[] slots = tile.getAugmentSlots();
        if (!(tile instanceof IUpgradeable) || !(tile instanceof TileAugmentableSecure)) {
            return slots == null ? 0 : slots.length;
        }
        try {
            Method slotMethod;
            synchronized (GET_NUM_AUGMENT_SLOTS_METHODS) {
                slotMethod = GET_NUM_AUGMENT_SLOTS_METHODS.get(tile.getClass());
                if (slotMethod == null) {
                    Class<?> type = tile.getClass();
                    while (type != null) {
                        try {
                            slotMethod = type.getDeclaredMethod("getNumAugmentSlots", int.class);
                            slotMethod.setAccessible(true);
                            break;
                        } catch (NoSuchMethodException ignored) {
                            type = type.getSuperclass();
                        }
                    }
                    if (slotMethod != null) {
                        GET_NUM_AUGMENT_SLOTS_METHODS.put(tile.getClass(), slotMethod);
                    }
                }
            }
            if (slotMethod == null) {
                return slots == null ? 0 : slots.length;
            }
            int level = Math.max(0, ((IUpgradeable) tile).getLevel());
            return Math.max(0, (Integer) slotMethod.invoke(tile, level));
        } catch (Throwable error) {
            return slots == null ? 0 : slots.length;
        }
    }

    /**
     * Preserves slot-independent Thermal kits before a downgrade shrinks the
     * original CoFH array. Kits may be placed in any visible slot, so copying
     * only the first N indices would otherwise silently lose a lower-tier kit.
     */
    public static void compactUpgradeItemsForSlots(ItemStack[] slots, int targetSlots) {
        if (slots == null || targetSlots <= 0 || targetSlots >= slots.length) {
            return;
        }
        int destination = 0;
        for (int source = targetSlots; source < slots.length; source++) {
            if (!isUpgrade(slots[source])) {
                continue;
            }
            while (destination < targetSlots
                    && slots[destination] != null
                    && !slots[destination].isEmpty()) {
                destination++;
            }
            if (destination >= targetSlots) {
                return;
            }
            slots[destination] = slots[source];
            slots[source] = ItemStack.EMPTY;
            destination++;
        }
    }

    public static final class PendingBaseState {
        public final int level;
        public final boolean creative;

        private PendingBaseState(int level, boolean creative) {
            this.level = level;
            this.creative = creative;
        }
    }

    public static boolean isUpgrade(ItemStack stack) {
        return AugmentHelper.isUpgradeItem(stack);
    }

    public static int getUpgradeLevel(ItemStack stack) {
        if (!isUpgrade(stack)) {
            return -1;
        }
        return ((IUpgradeItem) stack.getItem()).getUpgradeLevel(stack);
    }

    public static boolean isSupported(IAugmentable tile) {
        return tile instanceof TileAugmentableSecure && tile instanceof IUpgradeable;
    }

    /**
     * Validates the two Thermal installation semantics:
     * - INCREMENTAL kits raise the machine exactly one level, so the current
     *   machine level must be upgradeLevel - 1.
     * - FULL kits convert any lower machine level to upgradeLevel.
     * A kit is still stored in the original Thermal augment inventory.
     */
    public static boolean canInstallUpgrade(IAugmentable tile, ItemStack upgrade) {
        if (!isSupported(tile) || !isUpgrade(upgrade)) {
            return false;
        }
        IUpgradeItem upgradeItem = (IUpgradeItem) upgrade.getItem();
        UpgradeType type = upgradeItem.getUpgradeType(upgrade);
        int upgradeLevel = upgradeItem.getUpgradeLevel(upgrade);
        if (type == UpgradeType.ENDER
                || upgradeLevel < CoreProps.LEVEL_MIN
                || upgradeLevel > CoreProps.LEVEL_MAX) {
            return false;
        }
        if (hasUpgradeAtLevel(tile, upgradeLevel)) {
            return false;
        }
        int currentLevel = ((IUpgradeable) tile).getLevel();
        if (type == UpgradeType.INCREMENTAL) {
            return currentLevel == upgradeLevel - 1;
        }
        if (type == UpgradeType.FULL) {
            return currentLevel < upgradeLevel;
        }
        if (type == UpgradeType.CREATIVE) {
            return currentLevel < CoreProps.LEVEL_MAX;
        }
        return false;
    }

    public static boolean canInstallUpgradeInSlot(IAugmentable tile, int slotIndex,
                                                    ItemStack upgrade) {
        if (!canInstallUpgrade(tile, upgrade)) {
            return false;
        }
        ItemStack[] slots = tile.getAugmentSlots();
        return slots != null
                && slotIndex >= 0
                && slotIndex < slots.length
                && slotIndex < getLogicalSlotCount(tile)
                && slots[slotIndex].isEmpty();
    }

    private static boolean hasUpgradeAtLevel(IAugmentable tile, int level) {
        ItemStack[] slots = tile.getAugmentSlots();
        if (slots == null) {
            return false;
        }
        for (ItemStack stack : slots) {
            if (isUpgrade(stack)
                    && ((IUpgradeItem) stack.getItem()).getUpgradeLevel(stack) == level) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasEmptySlot(IAugmentable tile) {
        if (tile == null || tile.getAugmentSlots() == null) {
            return false;
        }
        ItemStack[] slots = tile.getAugmentSlots();
        int limit = Math.min(slots.length, getLogicalSlotCount(tile));
        for (int i = 0; i < limit; i++) {
            if (slots[i].isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static boolean installIntoSlot(IAugmentable tile, ItemStack upgrade) {
        if (!canInstallUpgrade(tile, upgrade)) {
            return false;
        }
        int targetLevel = getRequiredLevel(tile, upgrade);
        if (targetLevel > ((IUpgradeable) tile).getLevel()
                && !prepareLevelForUpgrade(tile, targetLevel)) {
            return false;
        }
        if (!hasEmptySlot(tile)) {
            return false;
        }

        ItemStack[] slots = tile.getAugmentSlots();
        int limit = Math.min(slots.length, getLogicalSlotCount(tile));
        for (int i = 0; i < limit; i++) {
            if (slots[i].isEmpty()) {
                ItemStack copy = upgrade.copy();
                copy.setCount(1);
                slots[i] = copy;
                tile.updateAugmentStatus();
                if (tile instanceof TileEntity) {
                    ((TileEntity) tile).markDirty();
                }
                ThermalUpgradeGuiRestart.refreshTileState(tile);
                return true;
            }
        }
        return false;
    }

    private static int getRequiredLevel(IAugmentable tile, ItemStack upgrade) {
        int current = ((IUpgradeable) tile).getLevel();
        IUpgradeItem item = (IUpgradeItem) upgrade.getItem();
        switch (item.getUpgradeType(upgrade)) {
            case INCREMENTAL:
                // Incremental kits only install on the immediately preceding tier.
                return Math.min(CoreProps.LEVEL_MAX, current + 1);
            case FULL:
                return Math.min(CoreProps.LEVEL_MAX, item.getUpgradeLevel(upgrade));
            case CREATIVE:
                return CoreProps.LEVEL_MAX;
            case ENDER:
            default:
                return current;
        }
    }

    public static boolean hasUpgrade(ItemStack[] slots) {
        if (slots == null) {
            return false;
        }
        for (ItemStack stack : slots) {
            if (isUpgrade(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasCreativeUpgrade(ItemStack[] slots) {
        if (slots == null) {
            return false;
        }
        for (ItemStack stack : slots) {
            if (isUpgrade(stack)
                    && ((IUpgradeItem) stack.getItem()).getUpgradeType(stack) == UpgradeType.CREATIVE) {
                return true;
            }
        }
        return false;
    }

    public static int getEffectiveLevel(ItemStack[] slots, int baseLevel) {
        int target = clampLevel(baseLevel);
        if (slots == null) {
            return target;
        }
        // Incremental kits form a contiguous chain from the base level.
        // Conversion kits may jump directly to their declared tier, but a
        // later incremental kit is valid only after the chain reaches it.
        boolean[] incremental = new boolean[CoreProps.LEVEL_MAX + 1];
        int conversionLevel = -1;
        boolean creative = false;
        for (ItemStack stack : slots) {
            if (!isUpgrade(stack)) {
                continue;
            }
            IUpgradeItem item = (IUpgradeItem) stack.getItem();
            UpgradeType type = item.getUpgradeType(stack);
            int level = clampLevel(item.getUpgradeLevel(stack));
            if (type == UpgradeType.CREATIVE) {
                creative = true;
            } else if (type == UpgradeType.FULL) {
                conversionLevel = Math.max(conversionLevel, level);
            } else if (type == UpgradeType.INCREMENTAL
                    && level >= 0 && level < incremental.length) {
                incremental[level] = true;
            }
        }
        if (creative) {
            return CoreProps.LEVEL_MAX;
        }
        target = Math.max(target, conversionLevel);
        boolean advanced = true;
        while (advanced && target < CoreProps.LEVEL_MAX) {
            advanced = false;
            int next = target + 1;
            if (next < incremental.length && incremental[next]) {
                target = next;
                advanced = true;
            }
        }
        return target;
    }

    public static void reconcileAfterMutation(IAugmentable tile, int removedLevel) {
        if (!isSupported(tile)) {
            return;
        }
        if (removedLevel >= 0) {
            // Removing any tier invalidates that tier and every higher tier.
            // The machine level is recalculated only after all dependent kits
            // have been removed, so it cannot remain at the old high tier.
            removeHigherLevelUpgrades(tile, removedLevel);
        }
        tile.updateAugmentStatus();
        // Remove any dependent incremental kit only after the old GUI has been
        // closed. The caller owns the return transaction, so this cannot
        // reorder the player's existing inventory while slotClick is active.
        removeInvalidIncrementalUpgrades(tile,
                ((IUpgradeable) tile).getLevel());
        tile.updateAugmentStatus();
        if (tile instanceof TileEntity) {
            ((TileEntity) tile).markDirty();
        }
    }

    private static void removeHigherLevelUpgrades(IAugmentable tile, int removedLevel) {
        ItemStack[] slots = tile.getAugmentSlots();
        if (slots == null) {
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = slots[i];
            if (!isUpgrade(stack)) {
                continue;
            }
            IUpgradeItem item = (IUpgradeItem) stack.getItem();
            // A duplicate at the removed tier is invalid as well. Removing it
            // here prevents an old duplicate from keeping the machine at the
            // tier that was just uninstalled.
            if (item.getUpgradeLevel(stack) >= removedLevel) {
                slots[i] = ItemStack.EMPTY;
                returnStackToPlayerOrDrop((TileEntity) tile, stack);
            }
        }
    }

    public static void removeInvalidIncrementalUpgrades(IAugmentable tile, int effectiveLevel) {
        if (tile == null || tile.getAugmentSlots() == null) {
            return;
        }
        ItemStack[] slots = tile.getAugmentSlots();
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = slots[i];
            if (!isUpgrade(stack)) {
                continue;
            }
            IUpgradeItem item = (IUpgradeItem) stack.getItem();
            if (item.getUpgradeType(stack) == UpgradeType.INCREMENTAL
                    && item.getUpgradeLevel(stack) > effectiveLevel) {
                slots[i] = ItemStack.EMPTY;
                returnStackToPlayerOrDrop((TileEntity) tile, stack);
            }
        }
    }

    /** Uses fixed empty main-inventory slots during a GUI mutation. */
    public static void beginReturnTransaction(EntityPlayer player) {
        RETURN_TRANSACTION.set(new ReturnTransaction(player));
    }

    public static void endReturnTransaction() {
        ReturnTransaction transaction = RETURN_TRANSACTION.get();
        RETURN_TRANSACTION.remove();
        if (transaction == null || transaction.player == null) {
            return;
        }
        // Flush only after the machine has finished recalculating and resizing
        // its augment array. Existing inventory indices are therefore left
        // untouched and every returned kit is placed deterministically into
        // an empty slot in encounter order.
        for (ItemStack stack : transaction.returned) {
            returnStackToExactInventoryOrDrop(transaction.player, stack);
        }
    }

    private static void returnStackToExactInventoryOrDrop(EntityPlayer player, ItemStack stack) {
        ItemStack remaining = stack == null ? ItemStack.EMPTY : stack.copy();
        if (remaining.isEmpty()) {
            return;
        }

        // Reuse the normal player-inventory stacking semantics while keeping
        // every existing slot at its original index.  The old implementation
        // only looked for empty slots, so a returned kit created a second
        // stack instead of joining an identical kit already in the inventory.
        int inventoryLimit = player.inventory.getInventoryStackLimit();
        for (int i = 0; i < player.inventory.mainInventory.size()
                && !remaining.isEmpty(); i++) {
            ItemStack existing = player.inventory.mainInventory.get(i);
            if (existing == null || existing.isEmpty()
                    || existing.getItem() != remaining.getItem()
                    || existing.getItemDamage() != remaining.getItemDamage()
                    || !ItemStack.areItemStackTagsEqual(existing, remaining)) {
                continue;
            }
            int maxStack = Math.min(inventoryLimit, existing.getMaxStackSize());
            int space = maxStack - existing.getCount();
            if (space <= 0) {
                continue;
            }
            int amount = Math.min(space, remaining.getCount());
            existing.grow(amount);
            remaining.shrink(amount);
        }

        for (int i = 0; i < player.inventory.mainInventory.size(); i++) {
            ItemStack existing = player.inventory.mainInventory.get(i);
            if (existing != null && !existing.isEmpty()) {
                continue;
            }
            int amount = Math.min(remaining.getCount(),
                    Math.min(inventoryLimit, remaining.getMaxStackSize()));
            ItemStack placed = remaining.copy();
            placed.setCount(amount);
            player.inventory.mainInventory.set(i, placed);
            remaining.shrink(amount);
            if (remaining.isEmpty()) {
                player.inventory.markDirty();
                return;
            }
        }
        player.inventory.markDirty();
        if (!remaining.isEmpty()) {
            player.dropItem(remaining, false);
        }
    }

    public static void returnStackToPlayerOrDrop(TileEntity tile, ItemStack stack) {
        if (tile == null || stack == null || stack.isEmpty()) {
            return;
        }
        World world = tile.getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        ItemStack remaining = stack.copy();
        ReturnTransaction transaction = RETURN_TRANSACTION.get();
        if (transaction != null && transaction.player != null
                && transaction.player.world == world) {
            transaction.returned.add(remaining);
            return;
        }
        EntityPlayer player = findOpenPlayer(tile);
        if (player != null) {
            player.inventory.addItemStackToInventory(remaining);
            player.inventory.markDirty();
            if (player instanceof EntityPlayerMP && player.openContainer != null) {
                ((EntityPlayerMP) player).sendContainerToPlayer(player.openContainer);
            }
            if (remaining.isEmpty()) {
                return;
            }
            player.dropItem(remaining, false);
            return;
        }
        BlockPos pos = tile.getPos();
        EntityItem entityItem = new EntityItem(world,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, remaining);
        world.spawnEntity(entityItem);
    }

    private static EntityPlayer findOpenPlayer(TileEntity tile) {
        World world = tile.getWorld();
        BlockPos pos = tile.getPos();
        EntityPlayer result = null;
        double bestDistance = 64.0D;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isDead || player.openContainer == null) {
                continue;
            }
            double dx = player.posX - (pos.getX() + 0.5D);
            double dy = player.posY - (pos.getY() + 0.5D);
            double dz = player.posZ - (pos.getZ() + 0.5D);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= bestDistance) {
                bestDistance = distance;
                result = player;
            }
        }
        return result;
    }

    private static int clampLevel(int level) {
        return Math.max(0, Math.min(CoreProps.LEVEL_MAX, level));
    }

    /**
     * Ends a return transaction without touching the player's inventory yet.
     * The Thermal container must be completely rebuilt first; otherwise its
     * old slot indices can still make returned kits land in shifted inventory
     * positions. The coordinator flushes these stacks after reopening the
     * replacement container.
     */
    public static List<ItemStack> detachReturnTransaction() {
        ReturnTransaction transaction = RETURN_TRANSACTION.get();
        RETURN_TRANSACTION.remove();
        List<ItemStack> result = new ArrayList<>();
        if (transaction == null) {
            return result;
        }
        for (ItemStack stack : transaction.returned) {
            if (stack != null && !stack.isEmpty()) {
                result.add(stack.copy());
            }
        }
        return result;
    }

    /** Flushes deferred kits into fixed empty main-inventory slots. */
    public static void flushReturnedStacks(EntityPlayer player, List<ItemStack> stacks) {
        if (player == null || stacks == null || stacks.isEmpty()) {
            return;
        }
        for (ItemStack stack : stacks) {
            returnStackToExactInventoryOrDrop(player, stack);
        }
        player.inventory.markDirty();
    }

    private static final class ReturnTransaction {
        private final EntityPlayer player;
        private final List<ItemStack> returned = new ArrayList<>();

        private ReturnTransaction(EntityPlayer player) {
            this.player = player;
        }
    }
}
