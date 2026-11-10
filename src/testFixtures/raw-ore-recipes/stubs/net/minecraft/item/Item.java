package net.minecraft.item;

import net.minecraft.util.ResourceLocation;

public class Item {
    private final ResourceLocation registryName;
    public Item(String domain) { registryName = new ResourceLocation(domain); }
    public ResourceLocation getRegistryName() { return registryName; }
}
