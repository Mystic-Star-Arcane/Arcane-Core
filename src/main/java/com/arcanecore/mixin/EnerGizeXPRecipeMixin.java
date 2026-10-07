package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPDisabledContent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Blocks Java smelting recipes that would refer to disabled EnerGizeXP entries. */
@Mixin(value = GameRegistry.class, remap = false)
public abstract class EnerGizeXPRecipeMixin {
    @Inject(
            method = "addSmelting(Lnet/minecraft/item/Item;Lnet/minecraft/item/ItemStack;F)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private static void arcaneCore$skipDisabledItemSmelting(
            Item input, ItemStack output, float experience, CallbackInfo callbackInfo) {
        if (EnerGizeXPDisabledContent.isDisabled(input)
                || EnerGizeXPDisabledContent.isDisabled(output)) {
            callbackInfo.cancel();
        }
    }

    @Inject(
            method = "addSmelting(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;F)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private static void arcaneCore$skipDisabledStackSmelting(
            ItemStack input, ItemStack output, float experience, CallbackInfo callbackInfo) {
        if (EnerGizeXPDisabledContent.isDisabled(input)
                || EnerGizeXPDisabledContent.isDisabled(output)) {
            callbackInfo.cancel();
        }
    }
}
