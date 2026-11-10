package net.minecraft.block;

import net.minecraft.util.ResourceLocation;

public final class Block {
    private final ResourceLocation name;
    private int opacity;

    public Block(String name, int opacity) {
        this.name = new ResourceLocation(name);
        this.opacity = opacity;
    }

    public ResourceLocation getRegistryName() {
        return name;
    }

    public Block setLightOpacity(int opacity) {
        this.opacity = opacity;
        return this;
    }

    public int getTestOpacity() {
        return opacity;
    }
}
