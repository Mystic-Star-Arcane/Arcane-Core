package com.arcanecore.thermal;

import net.minecraftforge.common.config.Configuration;

import java.io.File;
import java.util.Locale;

/** Configuration for the three reception-coil tiers. */
public final class ReceptionCoilConfig {
    private static final String CATEGORY = "ReceptionCoils";

    private static final String[] DEFAULT_POWER_FORMULAS = {"x+", "x+", "x*"};
    private static final double[] DEFAULT_POWER_VALUES = {1.5D, 2.0D, 3.0D};
    private static final String[] DEFAULT_ENERGY_FORMULAS = {"x*", "x*", "x*"};
    private static final double[] DEFAULT_ENERGY_VALUES = {15.0D, 40.0D, 90.0D};

    private static final String[] powerFormulas = DEFAULT_POWER_FORMULAS.clone();
    private static final double[] powerValues = DEFAULT_POWER_VALUES.clone();
    private static final String[] energyFormulas = DEFAULT_ENERGY_FORMULAS.clone();
    private static final double[] energyValues = DEFAULT_ENERGY_VALUES.clone();

    private static int maxInstalledTotal = 4;
    private static int maxInstalledPerTier = 4;

    private ReceptionCoilConfig() {
    }

    public static void load(File file) {
        Configuration configuration = new Configuration(file);
        configuration.load();

        for (int index = 0; index < 3; index++) {
            int tier = index + 1;
            powerFormulas[index] = readFormula(configuration, "PowerFormulaLevel" + tier,
                    DEFAULT_POWER_FORMULAS[index], "Power formula: x+ means X + value; x* means X * value.");
            powerValues[index] = configuration.get(CATEGORY, "PowerValueLevel" + tier,
                    DEFAULT_POWER_VALUES[index], "Power formula value for level " + tier + ".").getDouble();
            energyFormulas[index] = readFormula(configuration, "EnergyFormulaLevel" + tier,
                    DEFAULT_ENERGY_FORMULAS[index], "Energy formula: x+ means X + value; x* means X * value.");
            energyValues[index] = configuration.get(CATEGORY, "EnergyValueLevel" + tier,
                    DEFAULT_ENERGY_VALUES[index], "Energy increase percentage value for level " + tier + ".").getDouble();
        }

        maxInstalledTotal = clamp(configuration.get(CATEGORY, "MaxInstalledTotal", 4,
                "Maximum number of reception coils installed in one machine." ).getInt());
        maxInstalledPerTier = clamp(configuration.get(CATEGORY, "MaxInstalledPerTier", 4,
                "Maximum number of reception coils of one tier installed in one machine." ).getInt());

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    private static String readFormula(Configuration configuration, String key, String defaultValue, String comment) {
        String formula = configuration.get(CATEGORY, key, defaultValue, comment).getString();
        formula = formula == null ? defaultValue : formula.trim().toLowerCase(Locale.ROOT);
        return "x*".equals(formula) ? "x*" : "x+";
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(64, value));
    }

    public static String powerFormula(int tier) {
        return powerFormulas[tier - 1];
    }

    public static double powerValue(int tier) {
        return powerValues[tier - 1];
    }

    public static String energyFormula(int tier) {
        return energyFormulas[tier - 1];
    }

    public static double energyValue(int tier) {
        return energyValues[tier - 1];
    }

    public static int maxInstalledTotal() {
        return maxInstalledTotal;
    }

    public static int maxInstalledPerTier() {
        return maxInstalledPerTier;
    }

    public static double evaluate(String formula, double value, int count) {
        return "x*".equals(formula) ? count * value : count + value;
    }
}
