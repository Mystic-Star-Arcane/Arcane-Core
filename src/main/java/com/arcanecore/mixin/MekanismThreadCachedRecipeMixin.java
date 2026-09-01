package com.arcanecore.mixin;

import com.arcanecore.mekanism.MekanismThreadUpgradeSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Applies the thread multiplier to Mekanism's maximum recipe operations. */
@Pseudo
@Mixin(targets = "mekanism.common.recipe.cache.CachedRecipe", remap = false)
public abstract class MekanismThreadCachedRecipeMixin {
    @ModifyArg(method = "process",
            at = @At(value = "INVOKE",
                    target = "Lmekanism/common/recipe/cache/CachedRecipe$OperationTracker;<init>(Ljava/util/Set;ZI)V"),
            index = 2, require = 1, remap = false)
    private int arcaneCore$scaleThreadOperations(int operations) {
        return MekanismThreadUpgradeSupport.scaleCachedRecipeOperations(this, operations);
    }
}
