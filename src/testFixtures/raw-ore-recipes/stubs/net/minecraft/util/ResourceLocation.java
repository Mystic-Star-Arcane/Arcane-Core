package net.minecraft.util;

public class ResourceLocation {
    private final String domain;
    private final String path;
    public ResourceLocation(String name) {
        int separator = name.indexOf(':');
        domain = separator < 0 ? name : name.substring(0, separator);
        path = separator < 0 ? "" : name.substring(separator + 1);
    }
    public String getResourceDomain() { return domain; }
    public String getResourcePath() { return path; }
    @Override public String toString() { return domain + ":" + path; }
}
