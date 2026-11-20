package net.minecraft.block;

import net.minecraft.util.ResourceLocation;

public final class Block {
    private final ResourceLocation name;

    public Block(String name) {
        this.name = name == null ? null : new ResourceLocation(name);
    }

    public ResourceLocation getRegistryName() {
        return name;
    }
}
