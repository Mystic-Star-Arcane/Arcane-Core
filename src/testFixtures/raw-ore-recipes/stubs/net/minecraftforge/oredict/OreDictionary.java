package net.minecraftforge.oredict;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public class OreDictionary {
    public static final int WILDCARD_VALUE = 32767;
    private static final List<String> NAMES = new ArrayList<>();
    private static final Map<Item, List<Integer>> ITEMS = new IdentityHashMap<>();
    public static void register(String name, Item item) {
        int index = NAMES.indexOf(name);
        if (index < 0) { NAMES.add(name); index = NAMES.size() - 1; }
        ITEMS.computeIfAbsent(item, ignored -> new ArrayList<>()).add(index);
    }
    public static int[] getOreIDs(ItemStack stack) {
        List<Integer> ids = ITEMS.get(stack.getItem());
        if (ids == null) return new int[0];
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }
    public static String getOreName(int id) { return NAMES.get(id); }
}
