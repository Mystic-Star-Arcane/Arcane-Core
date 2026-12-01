package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import com.arcanecore.thermal.ThermalUpgradeContainerTracker;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileCore;
import cofh.core.gui.container.ContainerTileAugmentable;
import cofh.core.gui.slot.SlotAugment;
import cofh.core.util.helpers.AugmentHelper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;


/** Restarts an open Thermal GUI after an augment slot mutation. */
@Mixin(value = ContainerTileAugmentable.class, remap = false)
public abstract class ThermalUpgradeContainerMixin {
    @Shadow(remap = false)
    @Final
    protected TileCore baseTile;

    /**
     * Keep the container index reserved for every possible Thermal augment
     * slot.  ContainerTileAugmentable normally puts the player inventory
     * immediately after the current augment array.  When a machine changes
     * from nine slots to six, the server therefore starts sending inventory
     * slot 0 at container index 33 while a client that still has the old
     * nine-slot view reads that packet as inventory index 33.  The visible
     * item then appears to move from hotbar slot 0 to main-inventory slot 33.
     *
     * Reserving the nine indices on both sides makes the player-inventory
     * mapping stable.  Slots beyond the machine's logical count are moved
     * outside the GUI and are rejected by ThermalUpgradeSlotMixin, so they
     * are not fake visible upgrade slots and cannot accept items.
     */
    @Shadow(remap = false)
    protected Slot[] augmentSlots;

    /**
     * ContainerCore's normal shift-click path only recognizes IAugmentItem.
     * Thermal's machine upgrade kits implement IUpgradeItem instead, so they
     * otherwise fall through to the machine inventory instead of entering the
     * expanded augment tab. Keep the original mergeItemStack path and extend
     * only this classification check; SlotAugment still performs the actual
     * level/duplicate/prerequisite validation.
     */
    @Redirect(method = "performMerge",
            at = @At(value = "INVOKE",
                    target = "Lcofh/core/util/helpers/AugmentHelper;isAugmentItem(Lnet/minecraft/item/ItemStack;)Z"),
            remap = false)
    private boolean arcaneCore$includeThermalUpgradeInShiftMerge(ItemStack stack) {
        return AugmentHelper.isAugmentItem(stack)
                || ThermalUpgradeSlotLogic.isUpgrade(stack);
    }

    @Inject(method = "addAugmentSlots", at = @At("HEAD"), cancellable = true,
            remap = false)
    private void arcaneCore$addStableAugmentSlots(CallbackInfo callbackInfo) {
        if (!(baseTile instanceof IAugmentable)
                || !ThermalUpgradeSlotLogic.isSupported((IAugmentable) baseTile)) {
            return;
        }

        IAugmentable tile = (IAugmentable) baseTile;
        ItemStack[] backingSlots = tile.getAugmentSlots();
        int logicalSlots = Math.max(0,
                ThermalUpgradeSlotLogic.getLogicalSlotCount(tile));
        int stableSlots = Math.max(9, logicalSlots);
        if (backingSlots != null) {
            stableSlots = Math.max(stableSlots, backingSlots.length);
        }

        augmentSlots = new Slot[stableSlots];
        for (int i = 0; i < stableSlots; i++) {
            SlotAugment slot = new SlotAugment(tile, null, i, 0, 0);
            if (i >= logicalSlots) {
                // Keep the slot in the container for a stable network index,
                // but do not let GuiContainer draw or hit-test it.
                slot.xPos = -1000;
                slot.yPos = -1000;
            }
            augmentSlots[i] = arcaneCore$addSlotToContainer(slot);
        }
        callbackInfo.cancel();
    }

    /**
     * addSlotToContainer is inherited from Container and cannot be shadowed
     * reliably by this mixin on the legacy Cleanroom/MixinBooter runtime.
     * Resolve the one-Slot inherited method without depending on MCP/SRG
     * method names.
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
                    // Try the next inherited declaration/bridge.
                }
            }
        }
        throw new IllegalStateException("Unable to add a Thermal augment slot");
    }


    @Inject(method = "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lnet/minecraft/tileentity/TileEntity;ZZ)V",
            at = @At("RETURN"), remap = false)
    private void arcaneCore$trackThermalContainer(InventoryPlayer inventory,
                                                    TileEntity tile,
                                                    boolean hasAugmentSlots,
                                                    boolean hasPlayerInventory,
                                                    CallbackInfo callbackInfo) {
        if (baseTile instanceof IAugmentable) {
            IAugmentable augmentable = (IAugmentable) baseTile;
            Container container = (Container) (Object) this;
            ThermalUpgradeContainerTracker.registerContainer(container, augmentable);
            ThermalUpgradeMutationCoordinator.rememberContainer(container, augmentable);

            // Forge constructs the server container before sending OpenGui and
            // the window contents. Send CoFH's current tier on that connection
            // first, so the client allocates the slots for a right-click upgrade.
            if (hasAugmentSlots && ThermalUpgradeSlotLogic.isSupported(augmentable)
                    && inventory != null && inventory.player instanceof EntityPlayerMP) {
                EntityPlayerMP viewer = (EntityPlayerMP) inventory.player;
                if (viewer.connection != null) {
                    SPacketUpdateTileEntity update = tile.getUpdatePacket();
                    if (update != null) {
                        viewer.connection.sendPacket(update);
                    }
                }
            }
        }
    }

    @Inject(method = {"detectAndSendChanges", "func_75142_b"}, at = @At("RETURN"), remap = false)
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
