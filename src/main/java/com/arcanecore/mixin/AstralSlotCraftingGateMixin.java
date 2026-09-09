package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchGate;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stops a locked Astral result before Container.slotClick removes it. */
@Mixin(value = Container.class, remap = false)
public abstract class AstralSlotCraftingGateMixin {
    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("HEAD"),
            cancellable = true, remap = false, require = 0)
    private void arcaneCore$blockLockedAstralCraft(int slotId, int dragType,
            ClickType clickType, EntityPlayer player,
            CallbackInfoReturnable<ItemStack> callback) {
        Container container = (Container) (Object) this;
        if (slotId < 0 || slotId >= container.inventorySlots.size()) {
            return;
        }
        Slot slot = container.inventorySlots.get(slotId);
        if (slot instanceof SlotCrafting) {
            ItemStack output = slot.getStack();
            if (!output.isEmpty() && AstralResearchGate.isResearchLocked(player, output)) {
                callback.setReturnValue(ItemStack.EMPTY);
            }
        }
    }
}
