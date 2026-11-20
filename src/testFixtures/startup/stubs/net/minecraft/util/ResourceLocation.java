package net.minecraft.util;

/** Only cache keys are needed; no Minecraft client is started by these tests. */
public class ResourceLocation {
    private final String value;

    public ResourceLocation(String value) {
        this.value = value;
    }

    public ResourceLocation(String namespace, String path) {
        this(namespace + ":" + path);
    }

    public String getResourceDomain() {
        return value.substring(0, value.indexOf(':'));
    }

    public String getResourcePath() {
        return value.substring(value.indexOf(':') + 1);
    }

    @Override
    public String toString() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other != null && getClass() == other.getClass() && value.equals(((ResourceLocation) other).value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
