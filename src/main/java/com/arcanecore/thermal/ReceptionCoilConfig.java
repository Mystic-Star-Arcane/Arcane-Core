package com.arcanecore.thermal;

import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;

import java.io.File;
import java.util.List;

/** Compatibility accessors for reception-coil definitions. */
public final class ReceptionCoilConfig {
    private ReceptionCoilConfig() {
    }

    public static void load(File file) {
        ArcaneCoreConfig.load(file);
    }

    public static List<AugmentDefinition> definitions() {
        return ArcaneCoreConfig.receptionCoils();
    }

    public static String identifier(int tier) {
        for (AugmentDefinition definition : definitions()) {
            if (definition.tier == tier) return definition.augmentIdentifier;
        }
        return "arcane_core_reception_coil_" + tier;
    }

    public static double evaluate(String formula, double value, int count) {
        return "x*".equals(formula) ? count * value : count + value;
    }
}
