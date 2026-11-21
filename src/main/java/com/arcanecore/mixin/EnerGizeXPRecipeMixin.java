package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPDisabledContent;
import com.google.gson.JsonObject;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.JsonContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reject affected JSON recipes before Forge tries to resolve removed items. */
@Mixin(value = CraftingHelper.class, remap = false)
public abstract class EnerGizeXPRecipeMixin {
    @Inject(
            method = "processConditions(Lcom/google/gson/JsonObject;Ljava/lang/String;Lnet/minecraftforge/common/crafting/JsonContext;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private static void arcaneCore$skipDisabledRecipes(
            JsonObject recipe, String memberName, JsonContext context,
            CallbackInfoReturnable<Boolean> callback) {
        if (EnerGizeXPDisabledContent.containsDisabledItem(recipe, context.getModId())) {
            callback.setReturnValue(false);
        }
    }
}
