package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import com.arcanecore.thermal.ThermalUpgradeContainerTracker;
import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import cofh.core.gui.slot.SlotAugment;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/** Restarts an open Thermal GUI after an augment slot mutation. */
@Mixin(value = ContainerTileAugmentable.class, remap = false)
public abstract class ThermalUpgradeContainerMixin {
    @Shadow(remap = false)
    @Final
    protected TileCore baseTile;

    @Shadow(remap = false)
    protected Slot[] augmentSlots;

    /**
     * The legacy container sizes this array from the backing augment array.
     * During a client-side downgrade an old container can still be rebuilt
     * while the machine already exposes fewer logical slots. Build only the
     * valid prefix so no new SlotAugment can point past the backing array.
     */
    @Inject(method = "addAugmentSlots", at = @At("HEAD"), cancellable = true,
            remap = false)
    private void arcaneCore$addLogicalAugmentSlots(CallbackInfo callbackInfo) {
        if (!(baseTile instanceof IAugmentable)) {
            return;
        }
        IAugmentable tile = (IAugmentable) baseTile;
        ItemStack[] backingSlots = tile.getAugmentSlots();
        if (backingSlots == null) {
            augmentSlots = new Slot[0];
            callbackInfo.cancel();
            return;
        }
        int logicalSlots = ThermalUpgradeSlotLogic.getLogicalSlotCount(tile);
        int slotCount = Math.max(0, Math.min(backingSlots.length, logicalSlots));
        if (slotCount >= backingSlots.length) {
            return;
        }
        augmentSlots = new Slot[slotCount];
        for (int i = 0; i < slotCount; i++) {
            augmentSlots[i] = arcaneCore$addSlotToContainer(
                    new SlotAugment(tile, null, i, 0, 0));
        }
        callbackInfo.cancel();
    }

    /**
     * Container.addSlotToContainer is inherited from the vanilla Container
     * class. Its name is MCP-mapped in the development environment and SRG
     * mapped in a packaged 1.12.2 client, so it cannot be shadowed with
     * remap=false from this third-party container mixin. Locate the inherited
     * one-Slot method without depending on either runtime name.
     */
    @Unique
    private Slot arcaneCore$addSlotToContainer(Slot slot) {
        for (Class<?> type = Container.class; type != null;
             type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if (parameters.length != 1
                        || parameters[0] != Slot.class
                        || !Slot.class.isAssignableFrom(method.getReturnType())) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    return (Slot) method.invoke(this, slot);
                } catch (Throwable ignored) {
                    // Try the next inherited method if this environment has
                    // a bridge or access-restricted declaration.
                }
            }
        }
        throw new IllegalStateException("Unable to add a Thermal augment slot");
    }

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
