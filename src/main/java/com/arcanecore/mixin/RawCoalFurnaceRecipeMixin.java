package com.arcanecore.mixin;

import com.arcanecore.compat.ffd.RawCoalRecipeCompat;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rejects raw-coal smelting registrations, including later scripted additions. */
@Mixin(value = FurnaceRecipes.class, remap = false)
public abstract class RawCoalFurnaceRecipeMixin {
    @Inject(method = {"addSmeltingRecipe", "func_151394_a"}, at = @At("HEAD"),
            cancellable = true, remap = false, require = 1)
    private void arcaneCore$rejectRawCoalSmelting(ItemStack input, ItemStack output,
                                                float experience, CallbackInfo callback) {
        if (RawCoalRecipeCompat.isRawCoal(input)) {
            callback.cancel();
        }
    }
}
