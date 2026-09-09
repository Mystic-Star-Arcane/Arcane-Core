package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchGate;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stops a locked Astral result from being taken from a normal crafting grid. */
@Mixin(value = SlotCrafting.class, remap = false)
public abstract class AstralSlotCraftingGateMixin {
    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$blockLockedAstralCraft(EntityPlayer player, ItemStack stack,
            CallbackInfoReturnable<ItemStack> callback) {
        if (AstralResearchGate.isResearchLocked(player, stack)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
