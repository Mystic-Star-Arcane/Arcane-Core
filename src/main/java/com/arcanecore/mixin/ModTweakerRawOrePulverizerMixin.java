package com.arcanecore.mixin;

import cofh.thermalexpansion.util.managers.machine.PulverizerManager;
import com.arcanecore.compat.ffd.RawOreRecipeCompat;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Thermal Expansion otherwise silently rejects an already registered input. */
@Pseudo
@Mixin(targets = "com.blamejared.compat.thermalexpansion.Pulverizer$Add", remap = false)
public abstract class ModTweakerRawOrePulverizerMixin {
    @Shadow private ItemStack input;
    @Shadow private ItemStack output;

    @Inject(method = "apply", at = @At("HEAD"), remap = false)
    private void arcaneCore$replaceRawOrePulverizing(CallbackInfo callback) {
        if (RawOreRecipeCompat.isRawTo(input, output, "dust")) {
            PulverizerManager.removeRecipe(input);
        }
    }
}
