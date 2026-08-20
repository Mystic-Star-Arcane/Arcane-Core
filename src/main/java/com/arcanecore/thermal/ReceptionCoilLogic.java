package com.arcanecore.thermal;

import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import com.arcanecore.item.ItemReceptionCoilAugment;
import cofh.api.core.IAugmentable;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/** Dynamic JSON-driven reception-coil compatibility and scaling. */
public final class ReceptionCoilLogic {
    private static final Map<IAugmentable, EnergyBaseline> ENERGY_BASELINES =
            new WeakHashMap<IAugmentable, EnergyBaseline>();
    private static final ResourceLocation THERMAL_AUGMENT =
            new ResourceLocation("thermalexpansion", "augment");

    private ReceptionCoilLogic() {
    }

    public static String getIdentifier(int tier) {
        return ReceptionCoilConfig.identifier(tier);
    }

    public static boolean isCoil(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ItemReceptionCoilAugment;
    }

    public static int getTier(ItemStack stack) {
        return isCoil(stack) ? ((ItemReceptionCoilAugment) stack.getItem()).getTier() : 0;
    }

    public static boolean isCoilIdentifier(String identifier) {
        for (AugmentDefinition definition : ArcaneCoreConfig.receptionCoils()) {
            if (definition.augmentIdentifier.equals(identifier)) return true;
        }
        return false;
    }

    public static boolean isMachinePowerCompatible(IAugmentable tile) {
        Item thermalAugment = ForgeRegistries.ITEMS.getValue(THERMAL_AUGMENT);
        return thermalAugment != null
                && tile.isValidAugment(new ItemStack(thermalAugment, 1, 128));
    }

    public static boolean canInstall(IAugmentable tile, int tier) {
        if (tier <= 0 || !isMachinePowerCompatible(tile)) return false;
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (stack.isEmpty()) return true;
            if (isCoil(stack) && getTier(stack) == tier
                    && stack.getCount() < stack.getMaxStackSize()) return true;
        }
        return false;
    }

    public static boolean hasCoils(IAugmentable tile) {
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (isCoil(stack) && stack.getCount() > 0) return true;
        }
        return false;
    }

    public static double powerMultiplier(IAugmentable tile) {
        double multiplier = 1.0D;
        for (AugmentDefinition definition : ArcaneCoreConfig.receptionCoils()) {
            int amount = count(tile, definition.augmentIdentifier);
            if (amount > 0) {
                double value = ReceptionCoilConfig.evaluate(
                        definition.powerFormula, definition.powerValue, amount);
                multiplier += Math.max(0.0D, value - 1.0D);
            }
        }
        return Math.max(1.0D, multiplier);
    }

    public static double energyMultiplier(IAugmentable tile) {
        double increase = 0.0D;
        for (AugmentDefinition definition : ArcaneCoreConfig.receptionCoils()) {
            int amount = count(tile, definition.augmentIdentifier);
            if (amount > 0) {
                increase += Math.max(0.0D, ReceptionCoilConfig.evaluate(
                        definition.energyFormula, definition.energyValue, amount));
            }
        }
        return 1.0D + increase / 100.0D;
    }

    public static int scale(int value, double multiplier) {
        if (value <= 0) return 0;
        double result = value * Math.max(1.0D, multiplier);
        return result >= Integer.MAX_VALUE ? Integer.MAX_VALUE
                : Math.max(1, (int) Math.round(result));
    }

    public static void refreshEnergyStorage(IAugmentable tile) {
        refreshEnergyStorage(tile, getEnergyStored(tile));
    }

    public static void refreshEnergyStorage(IAugmentable tile, int preservedEnergy) {
        try {
            Object config = getField(tile, "energyConfig");
            Object storage = getField(tile, "energyStorage");
            if (config == null || storage == null) return;

            int currentCapacity = getIntField(config, "maxEnergy");
            int currentPower = getIntField(config, "maxPower");
            int currentMaxPowerLevel = getIntFieldOrDefault(config, "maxPowerLevel", currentPower);
            int currentMinPowerLevel = getIntFieldOrDefault(config, "minPowerLevel", 0);
            int currentMinPower = getIntFieldOrDefault(config, "minPower", 0);
            int currentEnergyRamp = getIntFieldOrDefault(config, "energyRamp", 1);

            EnergyBaseline baseline = ENERGY_BASELINES.get(tile);
            if (baseline == null || !baseline.matchesApplied(currentCapacity, currentPower,
                    currentMaxPowerLevel, currentMinPowerLevel, currentMinPower, currentEnergyRamp)) {
                baseline = new EnergyBaseline(currentCapacity, currentPower, currentMaxPowerLevel,
                        currentMinPowerLevel, currentMinPower, currentEnergyRamp);
                ENERGY_BASELINES.put(tile, baseline);
            }

            double power = powerMultiplier(tile);
            int parallel = ParallelAugmentLogic.getParallelFactor(tile);
            int capacity = scale(baseline.baseCapacity, power * parallel);
            int maxPower = scale(baseline.basePower, power);
            int maxPowerLevel = scale(baseline.baseMaxPowerLevel, power);
            int minPowerLevel = scale(baseline.baseMinPowerLevel, power);
            int minPower = scale(baseline.baseMinPower, power);

            setIntField(config, "maxEnergy", capacity);
            setIntField(config, "maxPower", maxPower);
            setIntFieldIfPresent(config, "maxPowerLevel", maxPowerLevel);
            setIntFieldIfPresent(config, "minPowerLevel", minPowerLevel);
            setIntFieldIfPresent(config, "minPower", minPower);
            setIntFieldIfPresent(config, "energyRamp", baseline.baseEnergyRamp);

            int stored = Math.max(0, preservedEnergy);
            invokeInt(storage, "setCapacity", capacity);
            setEnergyStored(tile, Math.min(stored, capacity));
            int transfer = scale(baseline.basePower * 4,
                    power * energyMultiplier(tile) * parallel);
            if (!invokeInt(storage, "setMaxTransfer", transfer)) {
                invokeInt(storage, "setMaxReceive", transfer);
            }

            baseline.appliedCapacity = capacity;
            baseline.appliedPower = maxPower;
            baseline.appliedMaxPowerLevel = maxPowerLevel;
            baseline.appliedMinPowerLevel = minPowerLevel;
            baseline.appliedMinPower = minPower;
            baseline.appliedEnergyRamp = baseline.baseEnergyRamp;
        } catch (ReflectiveOperationException ignored) {
            // A different CoFH build must not prevent machines from loading.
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
            // A different CoFH build must not prevent processing.
        }
    }

    private static int count(IAugmentable tile, String identifier) {
        int result = 0;
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (isCoil(stack)
                    && identifier.equals(((ItemReceptionCoilAugment) stack.getItem())
                    .getDefinition().augmentIdentifier)) {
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

    private static boolean invokeInt(Object object, String name, int value)
            throws ReflectiveOperationException {
        Method method = findMethod(object.getClass(), name, int.class);
        if (method == null) return false;
        method.setAccessible(true);
        method.invoke(object, value);
        return true;
    }

    private static Object invokeReturning(Object object, String name)
            throws ReflectiveOperationException {
        Method method = findMethod(object.getClass(), name);
        if (method == null) throw new NoSuchMethodException(name);
        method.setAccessible(true);
        return method.invoke(object);
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredMethod(name, parameterTypes);
            } catch (NoSuchMethodException ignored) {
                // Continue through the superclass chain.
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

        private EnergyBaseline(int capacity, int power, int maxPowerLevel,
                               int minPowerLevel, int minPower, int energyRamp) {
            baseCapacity = capacity;
            basePower = power;
            baseMaxPowerLevel = maxPowerLevel;
            baseMinPowerLevel = minPowerLevel;
            baseMinPower = minPower;
            baseEnergyRamp = energyRamp;
        }

        private boolean matchesApplied(int capacity, int power, int maxPowerLevel,
                                       int minPowerLevel, int minPower, int energyRamp) {
            return capacity == appliedCapacity && power == appliedPower
                    && maxPowerLevel == appliedMaxPowerLevel
                    && minPowerLevel == appliedMinPowerLevel
                    && minPower == appliedMinPower && energyRamp == appliedEnergyRamp;
        }
    }

    private static int getIntFieldOrDefault(Object object, String name, int fallback) {
        try {
            return getIntField(object, name);
        } catch (ReflectiveOperationException ignored) {
            return fallback;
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
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Continue through the superclass chain.
            }
        }
        throw new NoSuchFieldException(name);
    }
}
