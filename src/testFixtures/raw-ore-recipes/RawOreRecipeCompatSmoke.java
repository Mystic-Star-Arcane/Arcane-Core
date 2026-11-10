import java.util.IdentityHashMap;
import java.util.Map;

import com.arcanecore.compat.ffd.RawOreRecipeCompat;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.recipe.RecipeHandler.AdvancedMachineInput;
import mekanism.common.recipe.RecipeHandler.Gas;
import mekanism.common.recipe.RecipeHandler.ItemStackInput;
import mekanism.common.recipe.RecipeHandler.Recipe;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

public class RawOreRecipeCompatSmoke {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        Item raw = new Item("farmers_future_delight");
        Item otherRaw = new Item("contenttweaker");
        Item dust = new Item("example");
        Item nugget = new Item("example");
        Item other = new Item("example");
        OreDictionary.register("rawAluminium", raw);
        OreDictionary.register("rawAluminum", otherRaw);
        OreDictionary.register("dustAluminum", dust);
        OreDictionary.register("nuggetAluminum", nugget);
        OreDictionary.register("dustCopper", other);
        ItemStack rawOne = new ItemStack(raw, 1, 0);
        ItemStack rawThree = new ItemStack(raw, 3, 0);
        ItemStack nuggetSix = new ItemStack(nugget, 6, 0);
        check(RawOreRecipeCompat.isRawTo(rawOne, nuggetSix, "nugget"), "aluminium alias");
        check(RawOreRecipeCompat.isRawTo(rawThree, new ItemStack(dust, 4, 0), "dust"), "dust ratio");
        check(!RawOreRecipeCompat.isRawTo(rawOne, new ItemStack(other, 1, 0), "dust"), "different material");

        Map<ItemStack, ItemStack> furnace = new IdentityHashMap<>();
        furnace.put(rawOne, new ItemStack(other, 1, 0));
        ItemStack foreignRaw = new ItemStack(otherRaw, 1, 0);
        furnace.put(foreignRaw, new ItemStack(other, 1, 0));
        ItemStack wildcard = new ItemStack(raw, 1, OreDictionary.WILDCARD_VALUE);
        furnace.put(wildcard, new ItemStack(other, 1, 0));
        check(RawOreRecipeCompat.removeExistingFurnaceRecipes(
                new ItemStack[] {rawThree}, nuggetSix, furnace) == 1, "remove raw furnace recipe");
        check(furnace.containsKey(foreignRaw) && furnace.containsKey(wildcard), "preserve unrelated recipes");
        check(RawOreRecipeCompat.removeExistingFurnaceRecipes(
                new ItemStack[] {foreignRaw}, new ItemStack(other, 1, 0), furnace) == 0,
                "do not remove non-nugget smelting");

        Recipe.ENRICHMENT_CHAMBER.get().put(new ItemStackInput(rawThree), "3 -> 4");
        Recipe.PURIFICATION_CHAMBER.get().put(new AdvancedMachineInput(rawOne, new Gas("oxygen")), "1 -> 2");
        Recipe.CHEMICAL_INJECTION_CHAMBER.get().put(new AdvancedMachineInput(rawThree, new Gas("hydrogenchloride")), "3 -> 8");
        check(RawOreRecipeCompat.keepExistingMekanismRecipe(RecipeHandler.class,
                "addEnrichmentChamberRecipe", new Object[] {rawOne, new Object()}), "enrichment override");
        check(RawOreRecipeCompat.keepExistingMekanismRecipe(RecipeHandler.class,
                "addPurificationChamberRecipe", new Object[] {rawOne, new Object()}), "purification override");
        check(RawOreRecipeCompat.keepExistingMekanismRecipe(RecipeHandler.class,
                "addChemicalInjectionChamberRecipe", new Object[] {rawOne, new Gas("hydrogenchloride"), new Object()}), "injection override");
        check(!RawOreRecipeCompat.keepExistingMekanismRecipe(RecipeHandler.class,
                "addCrusherRecipe", new Object[] {rawOne, new Object()}), "preserve other machines");
        check(!RawOreRecipeCompat.keepExistingMekanismRecipe(RecipeHandler.class,
                "addEnrichmentChamberRecipe", new Object[] {foreignRaw, new Object()}), "preserve non-FFD registration");
        Recipe.PURIFICATION_CHAMBER.get().clear();
        Recipe.PURIFICATION_CHAMBER.get().put(new AdvancedMachineInput(rawOne, new Gas("brine")), "other gas");
        check(!RawOreRecipeCompat.keepExistingMekanismRecipe(RecipeHandler.class,
                "addPurificationChamberRecipe", new Object[] {rawOne, new Object()}), "preserve different gas");
        System.out.println("Raw ore recipe conflict smoke test passed");
    }
}
