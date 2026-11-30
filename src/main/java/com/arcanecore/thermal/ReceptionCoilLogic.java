package com.arcanecore.thermal;

import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import com.arcanecore.item.ItemReceptionCoilAugment;
import cofh.api.core.IAugmentable;
import cofh.core.util.core.EnergyConfig;
import cofh.redstoneflux.impl.EnergyStorage;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/** Dynamic JSON-driven reception-coil compatibility and scaling. */
public final class ReceptionCoilLogic {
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

    /** Called once after Thermal has reset its energy config and reapplied native augments. */
    public static void refreshEnergyStorage(IAugmentable tile, EnergyConfig config,
                                            EnergyStorage storage, int preservedEnergy) {
        double power = powerMultiplier(tile);
        double energy = energyMultiplier(tile);
        int parallel = ParallelAugmentLogic.getParallelFactor(tile);
        if (power > 1.0D || energy > 1.0D || parallel > 1) {
            // A machine's mode can set a different receive cap than maxPower * 4.
            // Change the live RF/FE input limit without changing the extract limit.
            int nativeReceive = storage.getMaxReceive();
            int capacity = scale(storage.getMaxEnergyStored(), power * parallel);
            config.maxEnergy = capacity;
            config.maxPower = scale(config.maxPower, power);
            config.maxPowerLevel = scale(config.maxPowerLevel, power);
            config.minPowerLevel = scale(config.minPowerLevel, power);
            config.minPower = scale(config.minPower, power);
            storage.setCapacity(capacity);
            storage.setMaxReceive(scale(nativeReceive, power * energy * parallel));
        }
        // The native refresh temporarily clamps any RF above the unmodified capacity.
        storage.setEnergyStored(preservedEnergy);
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
}
