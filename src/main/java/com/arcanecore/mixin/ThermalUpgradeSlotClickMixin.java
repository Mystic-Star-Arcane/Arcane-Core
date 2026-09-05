package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the complete vanilla click transaction for Thermal augment GUIs. */
@Mixin(Container.class)
public abstract class ThermalUpgradeSlotClickMixin {
    @Inject(method = "func_184996_a(IILnet/minecraft/inventory/ClickType;Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;", at = @At("HEAD"), remap = false)
    private void arcaneCore$beforeSlotClick(int slotId, int dragType, ClickType clickTypeIn,
            EntityPlayer player, CallbackInfoReturnable<ItemStack> callbackInfo) {
        ThermalUpgradeMutationCoordinator.before((Container) (Object) this, player);
        ThermalUpgradeMutationCoordinator.remember((Container) (Object) this);
    }

    @Inject(method = "func_184996_a(IILnet/minecraft/inventory/ClickType;Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;", at = @At("RETURN"), remap = false)
    private void arcaneCore$afterSlotClick(int slotId, int dragType, ClickType clickTypeIn,
            EntityPlayer player, CallbackInfoReturnable<ItemStack> callbackInfo) {
        ThermalUpgradeMutationCoordinator.after((Container) (Object) this, player);
    }
}
