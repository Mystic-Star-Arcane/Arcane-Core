package com.arcanecore.mixin.startup;

import com.arcanecore.compat.startup.FdRecipeResourceIndex;
import net.minecraftforge.fml.common.ModContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Pseudo
@Mixin(targets = "com.wdcftgg.farmersdelightlegacy.common.util.RecipeResourceScanner", remap = false)
public abstract class FarmersDelightRecipeScanMixin {
    @Inject(method = "collectResources(Lnet/minecraftforge/fml/common/ModContainer;Ljava/lang/String;Ljava/util/List;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private static void arcaneCore$skipAbsentRecipeDirectories(ModContainer mod, String recipeDirectory,
            List<?> resources, CallbackInfo callback) {
        String path = "assets/" + mod.getModId() + "/fd_recipes/" + recipeDirectory;
        if (!FdRecipeResourceIndex.mayContain(mod.getSource(), path)) callback.cancel();
    }
}
