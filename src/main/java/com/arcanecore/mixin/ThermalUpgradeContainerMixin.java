package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import com.arcanecore.thermal.ThermalUpgradeContainerTracker;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Restarts an open Thermal GUI after an augment slot mutation. */
@Mixin(value = ContainerTileAugmentable.class, remap = false)
public abstract class ThermalUpgradeContainerMixin {
    @Shadow(remap = false)
    @Final
    protected TileCore baseTile;

    @Inject(method = "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lnet/minecraft/tileentity/TileEntity;ZZ)V",
            at = @At("RETURN"), remap = false)
    private void arcaneCore$trackThermalContainer(InventoryPlayer inventory,
                                                    TileEntity tile,
                                                    boolean hasAugmentSlots,
                                                    boolean hasPlayerInventory,
                                                    CallbackInfo callbackInfo) {
        if (baseTile instanceof IAugmentable) {
            arcaneCore$trimClientAugmentSlots((IAugmentable) baseTile);
            ThermalUpgradeContainerTracker.registerContainer(
                    (Container) (Object) this, (IAugmentable) baseTile);
            ThermalUpgradeMutationCoordinator.rememberContainer(
                    (Container) (Object) this, (IAugmentable) baseTile);
        }
    }

    /**
     * A client can construct the replacement Thermal container while its tile
     * still exposes the old high-tier array. Remove only excess augment slots
     * after construction, keeping both container lists parallel. This does
     * not mutate the tile or re-enter Thermal's update logic.
     */
    private void arcaneCore$trimClientAugmentSlots(IAugmentable tile) {
        if (!(tile instanceof TileEntity)
                || ((TileEntity) tile).getWorld() == null
                || !((TileEntity) tile).getWorld().isRemote) {
            return;
        }
        int logicalSlots = ThermalUpgradeSlotLogic.getLogicalSlotCount(tile);
        Container container = (Container) (Object) this;
        int augmentIndex = 0;
        for (int i = 0; i < container.inventorySlots.size();) {
            Slot slot = container.inventorySlots.get(i);
            if (slot != null && slot.getClass().getName().contains("SlotAugment")) {
                if (augmentIndex >= logicalSlots) {
                    container.inventorySlots.remove(i);
                    if (i < container.inventoryItemStacks.size()) {
                        container.inventoryItemStacks.remove(i);
                    }
                    continue;
                }
                augmentIndex++;
            }
            i++;
        }
        arcaneCore$renumberContainerSlots(container);
    }

    /** Keeps Slot.slotNumber aligned after removing phantom client slots. */
    private void arcaneCore$renumberContainerSlots(Container container) {
        try {
            java.lang.reflect.Field slotNumber = null;
            for (String name : new String[]{"slotNumber", "field_75221_f"}) {
                try {
                    slotNumber = Slot.class.getDeclaredField(name);
                    slotNumber.setAccessible(true);
                    break;
                } catch (NoSuchFieldException ignored) {
                    // Try the obfuscated/deobfuscated field name.
                }
            }
            if (slotNumber == null) {
                return;
            }
            for (int i = 0; i < container.inventorySlots.size(); i++) {
                slotNumber.setInt(container.inventorySlots.get(i), i);
            }
        } catch (Throwable ignored) {
            // Slot list synchronization remains safe even if the field name
            // differs in a legacy runtime.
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
