package com.arcanecore.compat.thaumicconcilium;

import com.buuz135.thaumicjei.category.InfusionCategory;
import com.keletu.thaumicconcilium.util.PolishRecipe;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.api.crafting.IThaumcraftRecipe;

/**
 * JEI bridge for the extra essentia/aspects required by Thaumic Concilium's
 * infusion recipes. The original mods remain untouched.
 */
@JEIPlugin
public final class ThaumicConciliumJeiPlugin implements IModPlugin {
    public static IJeiRuntime runtime;

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        // The compatibility recipe uses ThaumicJEI's existing infusion category.
    }

    @Override
    public void register(IModRegistry registry) {
        if (!isAvailable()) {
            return;
        }

        List<CrystalInfusionWrapper> wrappers = new ArrayList<CrystalInfusionWrapper>();
        for (ResourceLocation key : ThaumcraftApi.getCraftingRecipes().keySet()) {
            IThaumcraftRecipe recipe = ThaumcraftApi.getCraftingRecipes().get(key);
            if (!(recipe instanceof InfusionRecipe)) {
                continue;
            }

            InfusionRecipe infusion = (InfusionRecipe) recipe;
            if (infusion.getRecipeInput() == null || !(infusion.recipeOutput instanceof ItemStack)) {
                continue;
            }

            AspectList extraAspects = PolishRecipe.getPolishmentRecipe((ItemStack) infusion.recipeOutput);
            if (extraAspects != null && extraAspects.size() > 0) {
                wrappers.add(new CrystalInfusionWrapper(infusion, extraAspects));
            }
        }

        if (!wrappers.isEmpty()) {
            registry.addRecipes(wrappers, InfusionCategory.UUID);
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        if (!isAvailable()) {
            return;
        }

        IRecipeCategory infusionCategory = jeiRuntime.getRecipeRegistry()
                .getRecipeCategory(InfusionCategory.UUID);
        if (infusionCategory == null) {
            return;
        }

        for (Object wrapper : jeiRuntime.getRecipeRegistry()
                .getRecipeWrappers(infusionCategory)) {
            if (!(wrapper instanceof InfusionCategory.InfusionWrapper)
                    || wrapper instanceof CrystalInfusionWrapper) {
                continue;
            }

            InfusionRecipe recipe = getRecipe((InfusionCategory.InfusionWrapper) wrapper);
            if (recipe != null && recipe.recipeOutput instanceof ItemStack
                    && PolishRecipe.getPolishmentRecipe((ItemStack) recipe.recipeOutput) != null) {
                jeiRuntime.getRecipeRegistry().hideRecipe((IRecipeWrapper) wrapper,
                        InfusionCategory.UUID);
            }
        }
    }

    private static boolean isAvailable() {
        return Loader.isModLoaded("thaumicconcilium") && Loader.isModLoaded("thaumicjei");
    }

    private static InfusionRecipe getRecipe(InfusionCategory.InfusionWrapper wrapper) {
        try {
            Field field = InfusionCategory.InfusionWrapper.class.getDeclaredField("recipe");
            field.setAccessible(true);
            return (InfusionRecipe) field.get(wrapper);
        } catch (ReflectiveOperationException | ClassCastException e) {
            return null;
        }
    }
}
