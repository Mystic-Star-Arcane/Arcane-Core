package net.minecraft.client.renderer.block.model;

import net.minecraft.util.ResourceLocation;

public final class ModelResourceLocation extends ResourceLocation {
    private final String variant;

    public ModelResourceLocation(String name, String variant) {
        super(name);
        this.variant = variant;
    }

    @Override
    public boolean equals(Object other) {
        return super.equals(other) && variant.equals(((ModelResourceLocation) other).variant);
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + variant.hashCode();
    }
}
