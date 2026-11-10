package com.arcanecore.mixin;

import com.arcanecore.compat.ffd.RawOreRecipeCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Do not let FFD's load-complete defaults replace existing scripted recipes. */
@Pseudo
@Mixin(targets = "xy177.farmersfuturedelight.common.registry.FFDRawOreCompat", remap = false)
public abstract class FFDRawOreMekanismRecipeMixin {
    @Shadow
    private static Object invokeStatic(Class<?> owner, String method, Object... args) {
        throw new AssertionError();
    }

    @Redirect(method = {"registerMekanism", "registerCustomMekanism"},
            at = @At(value = "INVOKE", target = "Lxy177/farmersfuturedelight/common/registry/FFDRawOreCompat;invokeStatic(Ljava/lang/Class;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 0, remap = false)
    private static Object arcaneCore$preferExistingRawRecipe(Class<?> owner, String method,
                                                             Object[] args) {
        if (RawOreRecipeCompat.keepExistingMekanismRecipe(owner, method, args)) {
            return null;
        }
        return invokeStatic(owner, method, args);
    }
}
