package com.arcanecore.compat.ffd;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;

/** Narrow conflict resolution for CraftTweaker's raw-ore processing recipes. */
public final class RawOreRecipeCompat {
    private static final AtomicBoolean REPORTED_MEKANISM_ERROR = new AtomicBoolean();

    private RawOreRecipeCompat() {
    }

    public static boolean isRawTo(ItemStack input, ItemStack output, String outputPrefix) {
        if (input == null || output == null || input.isEmpty() || output.isEmpty()) {
            return false;
        }
        for (int rawId : OreDictionary.getOreIDs(input)) {
            String raw = OreDictionary.getOreName(rawId);
            if (!raw.startsWith("raw") || raw.length() == 3) {
                continue;
            }
            String material = canonicalMaterial(raw.substring(3));
            for (int outputId : OreDictionary.getOreIDs(output)) {
                String name = OreDictionary.getOreName(outputId);
                if (name.startsWith(outputPrefix) && name.length() > outputPrefix.length()
                        && material.equals(canonicalMaterial(name.substring(outputPrefix.length())))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static int removeExistingFurnaceRecipes(ItemStack[] inputs, ItemStack output,
            Map<ItemStack, ItemStack> recipes) {
        if (inputs == null || recipes == null) {
            return 0;
        }
        int removed = 0;
        for (ItemStack input : inputs) {
            if (!isRawTo(input, output, "nugget")) {
                continue;
            }
            Iterator<Map.Entry<ItemStack, ItemStack>> iterator = recipes.entrySet().iterator();
            while (iterator.hasNext()) {
                ItemStack existing = iterator.next().getKey();
                // Do not remove wildcard recipes covering other metadata values.
                if (existing != null && existing.getMetadata() != OreDictionary.WILDCARD_VALUE
                        && ItemStack.areItemsEqual(existing, input)
                        && ItemStack.areItemStackTagsEqual(existing, input)) {
                    iterator.remove();
                    removed++;
                }
            }
        }
        return removed;
    }

    /** FFD runs after Mekanism applies CraftTweaker actions; keep an existing
     * same-input recipe instead of replacing it with FFD's default ratio. */
    public static boolean keepExistingMekanismRecipe(Class<?> owner, String method, Object[] args) {
        if (owner == null || !"mekanism.common.recipe.RecipeHandler".equals(owner.getName())
                || args == null || args.length < 2 || !(args[0] instanceof ItemStack)) {
            return false;
        }
        String recipeField;
        String keyItemField;
        String expectedGas;
        switch (method) {
            case "addEnrichmentChamberRecipe":
                recipeField = "ENRICHMENT_CHAMBER";
                keyItemField = "ingredient";
                expectedGas = null;
                break;
            case "addPurificationChamberRecipe":
                recipeField = "PURIFICATION_CHAMBER";
                keyItemField = "itemStack";
                expectedGas = "oxygen";
                break;
            case "addChemicalInjectionChamberRecipe":
                recipeField = "CHEMICAL_INJECTION_CHAMBER";
                keyItemField = "itemStack";
                expectedGas = "hydrogenchloride";
                break;
            default:
                return false;
        }
        ItemStack raw = (ItemStack) args[0];
        if (raw.isEmpty() || raw.getItem().getRegistryName() == null
                || !"farmers_future_delight".equals(raw.getItem().getRegistryName().getResourceDomain())
                || !hasRawOreName(raw)) {
            return false;
        }
        try {
            Class<?> recipeClass = Class.forName(owner.getName() + "$Recipe", false, owner.getClassLoader());
            Object recipeType = recipeClass.getField(recipeField).get(null);
            Map<?, ?> map = (Map<?, ?>) recipeClass.getMethod("get").invoke(recipeType);
            for (Object key : map.keySet()) {
                if (key == null) {
                    continue;
                }
                Field itemField = key.getClass().getField(keyItemField);
                Object value = itemField.get(key);
                if (!(value instanceof ItemStack)
                        || !ItemStack.areItemsEqual(raw, (ItemStack) value)
                        || !ItemStack.areItemStackTagsEqual(raw, (ItemStack) value)) {
                    continue;
                }
                if (expectedGas == null) {
                    return true;
                }
                Object gas = key.getClass().getField("gasType").get(key);
                if (gas != null) {
                    Method getName = gas.getClass().getMethod("getName");
                    if (expectedGas.equals(getName.invoke(gas))) {
                        return true;
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            if (REPORTED_MEKANISM_ERROR.compareAndSet(false, true)) {
                LogManager.getLogger("ArcaneCore raw ore recipes").error(
                        "Could not inspect existing Mekanism recipes; FFD defaults remain enabled", error);
            }
        }
        return false;
    }

    private static boolean hasRawOreName(ItemStack stack) {
        for (int id : OreDictionary.getOreIDs(stack)) {
            String name = OreDictionary.getOreName(id);
            if (name.startsWith("raw") && name.length() > 3) {
                return true;
            }
        }
        return false;
    }

    private static String canonicalMaterial(String name) {
        String value = name.toLowerCase(Locale.ROOT);
        if ("aluminium".equals(value)) {
            return "aluminum";
        }
        if ("mythril".equals(value)) {
            return "mithril";
        }
        return value;
    }
}
