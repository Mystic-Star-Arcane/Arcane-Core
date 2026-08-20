package com.arcanecore.thermal;
import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import java.io.File;
public final class ReceptionCoilConfig {
    private ReceptionCoilConfig() { }
    public static void load(File file) { ArcaneCoreConfig.load(file); }
    private static AugmentDefinition d(int tier) { return ArcaneCoreConfig.definition("reception_coil_" + tier); }
    public static String identifier(int tier) { return d(tier).augmentIdentifier; }
    public static String powerFormula(int tier) { return d(tier).powerFormula; }
    public static double powerValue(int tier) { return d(tier).powerValue; }
    public static String energyFormula(int tier) { return d(tier).energyFormula; }
    public static double energyValue(int tier) { return d(tier).energyValue; }
    public static double evaluate(String formula,double value,int count){return "x*".equals(formula)?count*value:count+value;}
}
