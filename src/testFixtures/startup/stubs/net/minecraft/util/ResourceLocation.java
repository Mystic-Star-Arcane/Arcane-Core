package net.minecraft.util;

/** Only cache keys are needed; no Minecraft client is started by these tests. */
public final class ResourceLocation {
    private final String value;

    public ResourceLocation(String value) {
        this.value = value;
    }

    @Override
    public String toString() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ResourceLocation && value.equals(((ResourceLocation) other).value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
