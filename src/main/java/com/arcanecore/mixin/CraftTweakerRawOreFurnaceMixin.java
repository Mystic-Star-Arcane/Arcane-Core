package com.arcanecore.mixin;

import com.arcanecore.compat.ffd.RawOreRecipeCompat;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace only a matching raw-ore input before adding its scripted nuggets. */
@Pseudo
@Mixin(targets = "crafttweaker.mc1120.actions.ActionAddFurnaceRecipe", remap = false)
public abstract class CraftTweakerRawOreFurnaceMixin {
    @Shadow @Final private ItemStack[] input;
    @Shadow @Final private ItemStack output;

    @Inject(method = "apply", at = @At("HEAD"), remap = false)
    private void arcaneCore$replaceRawOreSmelting(CallbackInfo callback) {
        RawOreRecipeCompat.removeExistingFurnaceRecipes(
                input, output, FurnaceRecipes.instance().getSmeltingList());
    }
}
