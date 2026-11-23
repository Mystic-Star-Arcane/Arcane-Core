package com.arcanecore.mixin;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Preserve the furnace recipe's yield for both normal and Fortune smelting drops. */
@Pseudo
@Mixin(targets = "hellfirepvp.astralsorcery.common.event.listener.EventHandlerServer", remap = false)
public abstract class AstralScorchingHeatDropsMixin {
    @Redirect(method = "onHarvest(Lnet/minecraftforge/event/world/BlockEvent$HarvestDropsEvent;)V",
            at = @At(value = "INVOKE", target = "Lhellfirepvp/astralsorcery/common/util/ItemUtils;copyStackWithSize(Lnet/minecraft/item/ItemStack;I)Lnet/minecraft/item/ItemStack;", remap = false),
            require = 2, allow = 2, remap = false)
    private ItemStack arcaneCore$preserveSmeltingYield(ItemStack recipeOutput, int ignoredCount) {
        // Astral forces both copies to one. Copy the recipe instead, including its count and NBT.
        return recipeOutput.copy();
    }
}
