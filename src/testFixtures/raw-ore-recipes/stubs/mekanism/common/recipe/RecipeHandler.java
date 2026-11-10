package mekanism.common.recipe;

import java.util.HashMap;
import net.minecraft.item.ItemStack;

public class RecipeHandler {
    public static class Recipe {
        public static final Recipe ENRICHMENT_CHAMBER = new Recipe();
        public static final Recipe PURIFICATION_CHAMBER = new Recipe();
        public static final Recipe CHEMICAL_INJECTION_CHAMBER = new Recipe();
        private final HashMap<Object, Object> recipes = new HashMap<>();
        public HashMap<Object, Object> get() { return recipes; }
    }
    public static class ItemStackInput {
        public final ItemStack ingredient;
        public ItemStackInput(ItemStack ingredient) { this.ingredient = ingredient; }
    }
    public static class AdvancedMachineInput {
        public final ItemStack itemStack;
        public final Gas gasType;
        public AdvancedMachineInput(ItemStack input, Gas gas) { itemStack = input; gasType = gas; }
    }
    public static class Gas {
        private final String name;
        public Gas(String name) { this.name = name; }
        public String getName() { return name; }
    }
}
