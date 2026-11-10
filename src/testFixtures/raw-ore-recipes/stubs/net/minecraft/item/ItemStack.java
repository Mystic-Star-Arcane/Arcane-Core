package net.minecraft.item;

public class ItemStack {
    private final Item item;
    private final int metadata;
    private final int count;

    public ItemStack(Item item, int count, int metadata) {
        this.item = item;
        this.count = count;
        this.metadata = metadata;
    }
    public Item getItem() { return item; }
    public int getMetadata() { return metadata; }
    public int getCount() { return count; }
    public boolean isEmpty() { return item == null || count <= 0; }
    public static boolean areItemsEqual(ItemStack a, ItemStack b) {
        return a.item == b.item && a.metadata == b.metadata;
    }
    public static boolean areItemStackTagsEqual(ItemStack a, ItemStack b) { return true; }
}
