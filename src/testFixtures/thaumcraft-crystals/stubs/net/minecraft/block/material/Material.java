package net.minecraft.block.material;

public final class Material {
    public static final Material ROCK = new Material(false);
    public static final Material AIR = new Material(false);
    public static final Material PLANTS = new Material(false);
    public static final Material LAVA = new Material(true);
    private final boolean liquid;
    private Material(boolean liquid) { this.liquid = liquid; }
    public boolean isLiquid() { return liquid; }
}
