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
import java.util.Map;
import java.util.WeakHashMap;

/** Rules and inventory handling for upgrade items stored in the original augment slots. */
public final class ThermalUpgradeSlotLogic {
    private static final Map<IAugmentable, PendingBaseState> PENDING_BASE_STATES = new WeakHashMap<>();
    private static Method SET_LEVEL_METHOD;
    private static final Map<Class<?>, Method> GET_NUM_AUGMENT_SLOTS_METHODS = new WeakHashMap<>();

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
        synchronized (PENDING_BASE_STATES) {
            PENDING_BASE_STATES.put(tile, new PendingBaseState(currentLevel, baseCreative));
        }
        if (setMachineLevel(tile, targetLevel)) {
            return true;
        }
        synchronized (PENDING_BASE_STATES) {
            PENDING_BASE_STATES.remove(tile);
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

    public static boolean isSupported(IAugmentable tile) {
        return tile instanceof TileAugmentableSecure && tile instanceof IUpgradeable;
    }

    public static boolean canInstallUpgrade(IAugmentable tile, ItemStack upgrade) {
        if (!isSupported(tile) || !isUpgrade(upgrade)) {
            return false;
        }
        IUpgradeItem upgradeItem = (IUpgradeItem) upgrade.getItem();
        UpgradeType type = upgradeItem.getUpgradeType(upgrade);
        int upgradeLevel = upgradeItem.getUpgradeLevel(upgrade);
        // Placement is independent of both the machine's current level and
        // the destination slot index. The installed set determines the
        // machine's effective level afterward.
        switch (type) {
            case INCREMENTAL:
                return upgradeLevel >= CoreProps.LEVEL_MIN && upgradeLevel <= CoreProps.LEVEL_MAX;
            case FULL:
                // Conversion/full kits deliberately ignore the current level. The effective
                // machine level is computed from the highest full kit in the slots.
                return upgradeLevel > 0 && upgradeLevel <= CoreProps.LEVEL_MAX;
            case CREATIVE:
                return true;
            case ENDER:
            default:
                return false;
        }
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
        if (!hasEmptySlot(tile)) {
            int targetLevel = getRequiredLevel(tile, upgrade);
            if (targetLevel <= ((IUpgradeable) tile).getLevel()
                    || !prepareLevelForUpgrade(tile, targetLevel)
                    || !hasEmptySlot(tile)) {
                return false;
            }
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
                return Math.min(CoreProps.LEVEL_MAX, item.getUpgradeLevel(upgrade));
            case FULL:
                return Math.max(current, Math.min(CoreProps.LEVEL_MAX, item.getUpgradeLevel(upgrade)));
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
        int fullLevel = target;
        boolean[] incremental = new boolean[CoreProps.LEVEL_MAX + 1];
        if (slots != null) {
            for (ItemStack stack : slots) {
                if (!isUpgrade(stack)) {
                    continue;
                }
                IUpgradeItem item = (IUpgradeItem) stack.getItem();
                UpgradeType type = item.getUpgradeType(stack);
                int level = item.getUpgradeLevel(stack);
                if (type == UpgradeType.CREATIVE) {
                    return CoreProps.LEVEL_MAX;
                }
                if (type == UpgradeType.FULL) {
                    fullLevel = Math.max(fullLevel, clampLevel(level));
                } else if (type == UpgradeType.INCREMENTAL
                        && level > 0 && level <= CoreProps.LEVEL_MAX) {
                    incremental[level] = true;
                }
            }
        }
        // A full/conversion kit establishes the starting level for subsequent
        // incremental upgrades; lower incremental kits do not need to be present.
        int incrementalLevel = fullLevel;
        while (incrementalLevel < CoreProps.LEVEL_MAX
                && incremental[incrementalLevel + 1]) {
            incrementalLevel++;
        }
        return Math.max(fullLevel, incrementalLevel);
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

    public static void returnStackToPlayerOrDrop(TileEntity tile, ItemStack stack) {
        if (tile == null || stack == null || stack.isEmpty()) {
            return;
        }
        World world = tile.getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        ItemStack remaining = stack.copy();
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
}
