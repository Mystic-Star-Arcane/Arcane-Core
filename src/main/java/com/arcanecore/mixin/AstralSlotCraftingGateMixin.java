package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchGate;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fallback gate for crafting containers whose slotClick path is overridden. */
@Mixin(value = SlotCrafting.class, remap = false)
public abstract class AstralSlotCraftingGateMixin {
    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$blockLockedAstralCraft(EntityPlayer player, ItemStack stack,
            CallbackInfoReturnable<ItemStack> callback) {
        if (AstralResearchGate.isUnrestrictedCrystalStack(stack)) {
            return;
        }
        if (AstralResearchGate.isUnrestrictedKnowledgeShareStack(stack)) {
            return;
        }
        if (AstralResearchGate.isUnrestrictedMarbleStack(stack)) {
            return;
        }
        if (AstralResearchGate.isResearchCraftingLocked(player, stack)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
