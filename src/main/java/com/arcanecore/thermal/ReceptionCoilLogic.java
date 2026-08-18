package com.arcanecore.thermal;

import com.arcanecore.item.ItemReceptionCoilAugment;
import cofh.api.core.IAugmentable;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Shared compatibility, multiplier, and energy-storage logic for the coils. */
public final class ReceptionCoilLogic {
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
        return count(tile, 0) < ReceptionCoilConfig.maxInstalledTotal()
                && count(tile, tier) < ReceptionCoilConfig.maxInstalledPerTier();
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
            Object target = tile;
            Object config = getField(target, "energyConfig");
            Object storage = getField(target, "energyStorage");
            if (config == null || storage == null) {
                return;
            }
            int baseCapacity = getIntField(config, "maxEnergy");
            int baseTransfer = getIntField(config, "maxPower") * 4;
            double multiplier = powerMultiplier(tile);
            int capacity = scale(baseCapacity, multiplier);
            int transfer = scale(baseTransfer, multiplier);
            invokeInt(storage, "setCapacity", capacity);
            if (!invokeInt(storage, "setMaxTransfer", transfer)) {
                invokeInt(storage, "setMaxReceive", transfer);
            }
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

    private static int count(IAugmentable tile, int tier) {
        int result = 0;
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (isCoil(stack) && (tier == 0 || getTier(stack) == tier)) {
                result++;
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
