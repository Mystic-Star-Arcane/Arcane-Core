package com.arcanecore.mixin;

import cofh.core.gui.container.ContainerCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes clicks on augmentable CoFH containers before they reach vanilla slot handling. */
@Mixin(value = ContainerCore.class, remap = false)
public abstract class ThermalUpgradeSlotClickMixin {
    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$beforeSlotClick(int slotId, int dragType, ClickType clickTypeIn,
            EntityPlayer player, CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (!((Object) this instanceof ContainerTileAugmentable)) {
            return;
        }
        if (ThermalUpgradeMutationCoordinator.isPlayerPending(player)) {
            callbackInfo.setReturnValue(player.inventory.getItemStack());
            return;
        }
        if (clickTypeIn == ClickType.QUICK_MOVE
                && ThermalUpgradeMutationCoordinator.handleShiftRemoval(
                (Container) (Object) this, slotId, player)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ThermalUpgradeMutationCoordinator.before((Container) (Object) this, player);
        ThermalUpgradeMutationCoordinator.remember((Container) (Object) this, player);
    }

    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("RETURN"),
            remap = false)
    private void arcaneCore$afterSlotClick(int slotId, int dragType, ClickType clickTypeIn,
            EntityPlayer player, CallbackInfoReturnable<ItemStack> callbackInfo) {
        if ((Object) this instanceof ContainerTileAugmentable) {
            ThermalUpgradeMutationCoordinator.after((Container) (Object) this, player);
        }
    }

    /**
     * Some 1.12.2 callers reach shift-click through transferStackInSlot
     * without passing through the mapped slotClick hook. Intercept that path
     * as well so the original Thermal slot range cannot compact the player's
     * inventory before a downgrade transaction restores it.
     */
    @Inject(method = {"transferStackInSlot", "func_82846_b"}, at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$interceptThermalTransfer(EntityPlayer player, int slotId,
                                                       CallbackInfoReturnable<ItemStack> callbackInfo) {
        if (!((Object) this instanceof ContainerTileAugmentable)) {
            return;
        }
        if (ThermalUpgradeMutationCoordinator.isPlayerPending(player)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (ThermalUpgradeMutationCoordinator.handleShiftRemoval(
                (Container) (Object) this, slotId, player)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }
}
