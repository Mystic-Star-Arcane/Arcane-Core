package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import com.arcanecore.thermal.ThermalUpgradeContainerTracker;
import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


/** Restarts an open Thermal GUI after an augment slot mutation. */
@Mixin(value = ContainerTileAugmentable.class, remap = false)
public abstract class ThermalUpgradeContainerMixin {
    @Shadow(remap = false)
    @Final
    protected TileCore baseTile;

    /**
     * The client can still hold the old nine-entry augment array when the
     * replacement container is constructed. Normalize only the machine
     * array before Thermal calculates its slot count; never edit the
     * container's player-inventory slots.
     */
    @Inject(method = "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lnet/minecraft/tileentity/TileEntity;ZZ)V",
            at = @At("HEAD"), remap = false)
    private void arcaneCore$prepareClientAugmentSlots(InventoryPlayer inventory,
                                                       TileEntity tile,
                                                       boolean hasAugmentSlots,
                                                       boolean hasPlayerInventory,
                                                       CallbackInfo callbackInfo) {
        if (tile instanceof IAugmentable) {
            ThermalUpgradeGuiRestart.prepareClientAugmentSlots(
                    (IAugmentable) tile);
        }
    }


    @Inject(method = "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lnet/minecraft/tileentity/TileEntity;ZZ)V",
            at = @At("RETURN"), remap = false)
    private void arcaneCore$trackThermalContainer(InventoryPlayer inventory,
                                                    TileEntity tile,
                                                    boolean hasAugmentSlots,
                                                    boolean hasPlayerInventory,
                                                    CallbackInfo callbackInfo) {
        if (baseTile instanceof IAugmentable) {
            ThermalUpgradeContainerTracker.registerContainer(
                    (Container) (Object) this, (IAugmentable) baseTile);
            ThermalUpgradeMutationCoordinator.rememberContainer(
                    (Container) (Object) this, (IAugmentable) baseTile);
        }
    }

    @Inject(method = "detectAndSendChanges", at = @At("RETURN"), remap = false)
    private void arcaneCore$restartAfterAugmentChange(CallbackInfo callbackInfo) {
        if (baseTile instanceof IAugmentable) {
            IAugmentable tile = (IAugmentable) baseTile;
            ThermalUpgradeContainerTracker.registerContainer(
                    (Container) (Object) this, tile);
            ThermalUpgradeMutationCoordinator.observeContainer(
                    (Container) (Object) this, tile);
        }
    }
}
