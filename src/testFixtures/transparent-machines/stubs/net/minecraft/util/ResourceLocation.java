package net.minecraft.util;

public final class ResourceLocation {
    private final String name;

    public ResourceLocation(String name) {
        this.name = name;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ResourceLocation && name.equals(((ResourceLocation) other).name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }
}
