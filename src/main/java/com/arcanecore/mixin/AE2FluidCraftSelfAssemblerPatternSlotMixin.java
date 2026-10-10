package com.arcanecore.mixin;

import com.arcanecore.compat.ae2fc.AE2FluidCraftMolecularCompat;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Allows ordinary AE2 crafting patterns in AE2FluidCraft's pattern slots. */
@Pseudo
@Mixin(targets = "com.glodblock.github.client.container.ContainerFluidAssembler$CraftPattern",
        remap = false)
public abstract class AE2FluidCraftSelfAssemblerPatternSlotMixin {

    @Inject(method = "func_75214_a", at = @At("RETURN"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$acceptOrdinaryCraftingPattern(
            final ItemStack stack, final CallbackInfoReturnable<Boolean> callbackInfo) {
        if (AE2FluidCraftMolecularCompat.isSupportedCraftingPattern(stack)
                && !callbackInfo.getReturnValue()) {
            callbackInfo.setReturnValue(true);
        }
    }
}
