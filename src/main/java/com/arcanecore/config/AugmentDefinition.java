package com.arcanecore.config;

/** One item entry from a group JSON definition. */
public final class AugmentDefinition {
    public boolean enabled = true;
    public String type = "";
    public String registryName = "";
    public String unlocalizedName = "";
    public String augmentIdentifier = "";
    public String model = "";
    public String texture = "";
    public int tier = 1;
    public String powerFormula = "x+";
    public double powerValue;
    public String energyFormula = "x*";
    public double energyValue;
    public int parallel;
}
