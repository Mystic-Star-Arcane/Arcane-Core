package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeContainerTracker;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import cofh.api.core.IAugmentable;
import cofh.core.gui.GuiContainerCore;
import cofh.core.gui.container.IAugmentableContainer;
import cofh.core.gui.element.tab.TabAugment;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps Thermal's augment tab from laying out the reserved stable slots. */
@Mixin(value = TabAugment.class, remap = false)
public abstract class ThermalUpgradeTabAugmentMixin {
    @Shadow(remap = false)
    private int numAugments;

    @Shadow(remap = false)
    private IAugmentableContainer myContainer;

    @Shadow(remap = false)
    private int slotsBorderX1;

    @Shadow(remap = false)
    private int slotsBorderX2;

    @Shadow(remap = false)
    private int slotsBorderY1;

    @Shadow(remap = false)
    private int slotsBorderY2;

    @Inject(method = "<init>(Lcofh/core/gui/GuiContainerCore;Lcofh/core/gui/container/IAugmentableContainer;)V",
            at = @At("RETURN"), remap = false)
    private void arcaneCore$useLogicalThermalSlotCount(GuiContainerCore gui,
                                                        IAugmentableContainer container,
                                                        CallbackInfo callbackInfo) {
        arcaneCore$syncLogicalThermalSlotCount();
    }

    @Inject(method = "<init>(Lcofh/core/gui/GuiContainerCore;ILcofh/core/gui/container/IAugmentableContainer;)V",
            at = @At("RETURN"), remap = false)
    private void arcaneCore$useLogicalThermalSlotCountWithSide(
            GuiContainerCore gui, int side, IAugmentableContainer container,
            CallbackInfo callbackInfo) {
        arcaneCore$syncLogicalThermalSlotCount();
    }

    /** Re-checks the count when a tile packet arrives just before the tab opens. */
    @Inject(method = "setFullyOpen", at = @At("HEAD"), remap = false)
    private void arcaneCore$syncBeforeOpening(CallbackInfo callbackInfo) {
        arcaneCore$syncLogicalThermalSlotCount();
    }

    @Unique
    private void arcaneCore$syncLogicalThermalSlotCount() {
        if (myContainer == null || !(myContainer instanceof Container)) {
            return;
        }
        IAugmentable tile = ThermalUpgradeContainerTracker.getTile(
                (Container) myContainer);
        if (!ThermalUpgradeSlotLogic.isSupported(tile)) {
            return;
        }

        Slot[] slots = myContainer.getAugmentSlots();
        int logicalSlots = Math.min(slots.length,
                Math.max(0, ThermalUpgradeSlotLogic.getLogicalSlotCount(tile)));
        numAugments = logicalSlots;

        // Rebuild the same border geometry as TabAugment's constructor, but
        // from the logical count rather than the nine reserved indices.
        slotsBorderX1 = 18;
        slotsBorderX2 = slotsBorderX1 + 60;
        slotsBorderY1 = 20;
        slotsBorderY2 = slotsBorderY1 + 42;
        if (numAugments > 0) {
            switch (numAugments) {
                case 4:
                    slotsBorderX1 += 9;
                    slotsBorderX2 -= 9;
                    break;
                case 5:
                case 6:
                    break;
                case 7:
                case 8:
                case 9:
                    slotsBorderY2 += 18;
                    break;
                default:
                    slotsBorderX1 += 9 * (3 - numAugments);
                    slotsBorderX2 = slotsBorderX1 + 18 * numAugments + 6;
                    slotsBorderY1 += 9;
                    slotsBorderY2 -= 9;
                    break;
            }
        }

        arcaneCore$hideReservedSlots(slots, logicalSlots);
    }

    @Unique
    private void arcaneCore$hideReservedSlots(Slot[] slots, int firstHidden) {
        for (int i = Math.max(0, firstHidden); i < slots.length; i++) {
            if (slots[i] != null) {
                slots[i].xPos = -1000;
                slots[i].yPos = -1000;
            }
        }
    }
}
