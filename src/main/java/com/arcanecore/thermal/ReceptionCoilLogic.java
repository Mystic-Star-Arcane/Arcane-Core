package com.arcanecore.thermal;

import com.arcanecore.item.ItemReceptionCoilAugment;
import cofh.api.core.IAugmentable;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/** Shared compatibility, multiplier, and energy-storage logic for the coils. */
public final class ReceptionCoilLogic {
    private static final Map<IAugmentable, EnergyBaseline> ENERGY_BASELINES =
            new WeakHashMap<IAugmentable, EnergyBaseline>();
    private static final String[] IDENTIFIERS = {
            "arcane_core_reception_coil_1",
            "arcane_core_reception_coil_2",
            "arcane_core_reception_coil_3"
    };
    private static final ResourceLocation THERMAL_AUGMENT =
            new ResourceLocation("thermalexpansion", "augment");

    private ReceptionCoilLogic() {
    }

    public static String getIdentifier(int tier) {
        return IDENTIFIERS[tier - 1];
    }

    public static boolean isCoil(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ItemReceptionCoilAugment;
    }

    public static int getTier(ItemStack stack) {
        return isCoil(stack) ? ((ItemReceptionCoilAugment) stack.getItem()).getTier() : 0;
    }

    public static boolean isCoilIdentifier(String identifier) {
        for (String value : IDENTIFIERS) {
            if (value.equals(identifier)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isMachinePowerCompatible(IAugmentable tile) {
        Item thermalAugment = ForgeRegistries.ITEMS.getValue(THERMAL_AUGMENT);
        if (thermalAugment == null) {
            return false;
        }
        // Thermal Expansion's Auxiliary Reception Coil is metadata 128.
        return tile.isValidAugment(new ItemStack(thermalAugment, 1, 128));
    }

    public static boolean canInstall(IAugmentable tile, int tier) {
        if (tier < 1 || tier > 3 || !isMachinePowerCompatible(tile)) {
            return false;
        }
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (stack.isEmpty()) {
                return true;
            }
            if (isCoil(stack) && getTier(stack) == tier
                    && stack.getCount() < stack.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasCoils(IAugmentable tile) {
        return count(tile, 0) > 0;
    }

    public static double powerMultiplier(IAugmentable tile) {
        double multiplier = 1.0D;
        for (int tier = 1; tier <= 3; tier++) {
            int amount = count(tile, tier);
            if (amount > 0) {
                double tierMultiplier = ReceptionCoilConfig.evaluate(
                        ReceptionCoilConfig.powerFormula(tier),
                        ReceptionCoilConfig.powerValue(tier), amount
                );
                multiplier += Math.max(0.0D, tierMultiplier - 1.0D);
            }
        }
        return Math.max(1.0D, multiplier);
    }

    public static double energyMultiplier(IAugmentable tile) {
        double increase = 0.0D;
        for (int tier = 1; tier <= 3; tier++) {
            int amount = count(tile, tier);
            if (amount > 0) {
                increase += Math.max(0.0D, ReceptionCoilConfig.evaluate(
                        ReceptionCoilConfig.energyFormula(tier),
                        ReceptionCoilConfig.energyValue(tier), amount
                ));
            }
        }
        return 1.0D + increase / 100.0D;
    }

    public static int scale(int value, double multiplier) {
        if (value <= 0) {
            return 0;
        }
        double result = value * Math.max(1.0D, multiplier);
        return result >= Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(1, (int) Math.round(result));
    }

    /**
     * Thermal keeps its EnergyConfig and EnergyStorage fields protected or
     * package-private. Reflection here avoids making the Mixin depend on
     * access details while still using Thermal's own storage implementation.
     */
    public static void refreshEnergyStorage(IAugmentable tile) {
        try {
            Object config = getField(tile, "energyConfig");
            Object storage = getField(tile, "energyStorage");
            if (config == null || storage == null) {
                return;
            }

            int currentCapacity = getIntField(config, "maxEnergy");
            int currentPower = getIntField(config, "maxPower");
            int currentMaxPowerLevel = getIntFieldOrDefault(config, "maxPowerLevel", currentPower);
            int currentMinPowerLevel = getIntFieldOrDefault(config, "minPowerLevel", 0);
            int currentMinPower = getIntFieldOrDefault(config, "minPower", 0);
            int currentEnergyRamp = getIntFieldOrDefault(config, "energyRamp", 1);

            EnergyBaseline baseline = ENERGY_BASELINES.get(tile);
            if (baseline == null || !baseline.matchesApplied(
                    currentCapacity, currentPower, currentMaxPowerLevel,
                    currentMinPowerLevel, currentMinPower, currentEnergyRamp)) {
                baseline = new EnergyBaseline(
                        currentCapacity, currentPower, currentMaxPowerLevel,
                        currentMinPowerLevel, currentMinPower, currentEnergyRamp
                );
                ENERGY_BASELINES.put(tile, baseline);
            }

            double multiplier = powerMultiplier(tile);
            int capacity = scale(baseline.baseCapacity, multiplier);
            int power = scale(baseline.basePower, multiplier);
            int maxPowerLevel = scale(baseline.baseMaxPowerLevel, multiplier);
            int minPowerLevel = scale(baseline.baseMinPowerLevel, multiplier);
            int minPower = scale(baseline.baseMinPower, multiplier);

            // Thermal's GUI and calcEnergy() read EnergyConfig.maxPower. Updating
            // only EnergyStorage leaves the displayed maximum at the original value.
            setIntField(config, "maxEnergy", capacity);
            setIntField(config, "maxPower", power);
            setIntFieldIfPresent(config, "maxPowerLevel", maxPowerLevel);
            setIntFieldIfPresent(config, "minPowerLevel", minPowerLevel);
            setIntFieldIfPresent(config, "minPower", minPower);
            setIntFieldIfPresent(config, "energyRamp", baseline.baseEnergyRamp);

            invokeInt(storage, "setCapacity", capacity);
            int transfer = scale(baseline.basePower * 4, multiplier);
            if (!invokeInt(storage, "setMaxTransfer", transfer)) {
                invokeInt(storage, "setMaxReceive", transfer);
            }
            baseline.appliedCapacity = capacity;
            baseline.appliedPower = power;
            baseline.appliedMaxPowerLevel = maxPowerLevel;
            baseline.appliedMinPowerLevel = minPowerLevel;
            baseline.appliedMinPower = minPower;
            baseline.appliedEnergyRamp = baseline.baseEnergyRamp;
        } catch (ReflectiveOperationException ignored) {
            // A different CoFH build should not prevent the machines from loading.
        }
    }

    public static int getEnergyStored(IAugmentable tile) {
        try {
            Object storage = getField(tile, "energyStorage");
            return ((Number) invokeReturning(storage, "getEnergyStored")).intValue();
        } catch (ReflectiveOperationException ignored) {
            return 0;
        }
    }

    public static void setEnergyStored(IAugmentable tile, int amount) {
        try {
            Object storage = getField(tile, "energyStorage");
            invokeInt(storage, "setEnergyStored", amount);
        } catch (ReflectiveOperationException ignored) {
            // A different CoFH build should not prevent processing.
        }
    }

    public static boolean install(IAugmentable tile, ItemStack augment) {
        if (!isCoil(augment) || !canInstall(tile, getTier(augment))) {
            return false;
        }

        int tier = getTier(augment);
        ItemStack[] slots = tile.getAugmentSlots();
        for (ItemStack slot : slots) {
            if (isCoil(slot) && getTier(slot) == tier
                    && slot.getCount() < slot.getMaxStackSize()) {
                slot.grow(1);
                tile.updateAugmentStatus();
                markDirty(tile);
                return true;
            }
        }

        for (int index = 0; index < slots.length; index++) {
            if (slots[index].isEmpty()) {
                ItemStack installed = augment.copy();
                installed.setCount(1);
                slots[index] = installed;
                tile.updateAugmentStatus();
                markDirty(tile);
                return true;
            }
        }
        return false;
    }

    private static void markDirty(IAugmentable tile) {
        if (tile instanceof TileEntity) {
            ((TileEntity) tile).markDirty();
        }
    }

    private static int count(IAugmentable tile, int tier) {
        int result = 0;
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (isCoil(stack) && (tier == 0 || getTier(stack) == tier)) {
                result += stack.getCount();
            }
        }
        return result;
    }

    private static Object getField(Object object, String name) throws ReflectiveOperationException {
        Field field = findField(object.getClass(), name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static int getIntField(Object object, String name) throws ReflectiveOperationException {
        Field field = findField(object.getClass(), name);
        field.setAccessible(true);
        return field.getInt(object);
    }

    private static boolean invokeInt(Object object, String name, int value) throws ReflectiveOperationException {
        Method method = findMethod(object.getClass(), name, int.class);
        if (method == null) {
            return false;
        }
        method.setAccessible(true);
        method.invoke(object, value);
        return true;
    }

    private static Object invokeReturning(Object object, String name) throws ReflectiveOperationException {
        Method method = findMethod(object.getClass(), name);
        if (method == null) {
            throw new NoSuchMethodException(name);
        }
        method.setAccessible(true);
        return method.invoke(object);
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredMethod(name, parameterTypes);
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    private static final class EnergyBaseline {
        private final int baseCapacity;
        private final int basePower;
        private final int baseMaxPowerLevel;
        private final int baseMinPowerLevel;
        private final int baseMinPower;
        private final int baseEnergyRamp;
        private int appliedCapacity;
        private int appliedPower;
        private int appliedMaxPowerLevel;
        private int appliedMinPowerLevel;
        private int appliedMinPower;
        private int appliedEnergyRamp;

        private EnergyBaseline(int baseCapacity, int basePower, int baseMaxPowerLevel,
                               int baseMinPowerLevel, int baseMinPower, int baseEnergyRamp) {
            this.baseCapacity = baseCapacity;
            this.basePower = basePower;
            this.baseMaxPowerLevel = baseMaxPowerLevel;
            this.baseMinPowerLevel = baseMinPowerLevel;
            this.baseMinPower = baseMinPower;
            this.baseEnergyRamp = baseEnergyRamp;
        }

        private boolean matchesApplied(int capacity, int power, int maxPowerLevel,
                                       int minPowerLevel, int minPower, int energyRamp) {
            return capacity == appliedCapacity
                    && power == appliedPower
                    && maxPowerLevel == appliedMaxPowerLevel
                    && minPowerLevel == appliedMinPowerLevel
                    && minPower == appliedMinPower
                    && energyRamp == appliedEnergyRamp;
        }
    }

    private static int getIntFieldOrDefault(Object object, String name, int defaultValue) {
        try {
            return getIntField(object, name);
        } catch (ReflectiveOperationException ignored) {
            return defaultValue;
        }
    }

    private static void setIntField(Object object, String name, int value)
            throws ReflectiveOperationException {
        Field field = findField(object.getClass(), name);
        field.setAccessible(true);
        field.setInt(object, value);
    }

    private static void setIntFieldIfPresent(Object object, String name, int value) {
        try {
            setIntField(object, name, value);
        } catch (ReflectiveOperationException ignored) {
            // Optional EnergyConfig fields vary between CoFH builds.
        }
    }
    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}
