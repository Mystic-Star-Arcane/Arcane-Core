package com.arcanecore.mixin;

import com.arcanecore.mekanism.MekanismThreadUpgradeSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.IntSupplier;

/** Applies the thread multiplier to Mekanism's maximum recipe operations. */
@Pseudo
@Mixin(targets = "mekanism.common.recipe.cache.CachedRecipe", remap = false)
public abstract class MekanismThreadCachedRecipeMixin {
    @Redirect(method = "process",
            at = @At(value = "INVOKE",
                    target = "Ljava/util/function/IntSupplier;getAsInt()I"),
            require = 0, remap = false)
    private int arcaneCore$scaleThreadOperations(IntSupplier baseline) {
        return MekanismThreadUpgradeSupport.scaleBaselineOperations(this, baseline);
    }
}
