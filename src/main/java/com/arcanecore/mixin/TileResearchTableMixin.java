package com.arcanecore.mixin;

import com.arcanecore.research.AutomaticScribingAction;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.common.tiles.crafting.TileResearchTable;

import java.util.Set;

/** Fallback hook for Thaumcraft builds that enter the table through startNewTheory. */
@Mixin(value = TileResearchTable.class, remap = false)
public abstract class TileResearchTableMixin {
    @Inject(method = "startNewTheory", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$activateAutomaticTools(EntityPlayer player, Set<String> mutators, CallbackInfo callbackInfo) {
        ItemStack mainHand = player.getHeldItemMainhand();
        ItemStack offHand = player.getHeldItemOffhand();
        ItemStack tool = AutomaticScribingAction.tryUse(player, mainHand)
                ? mainHand
                : offHand;
        if (tool == offHand && AutomaticScribingAction.tryUse(player, offHand)) {
            callbackInfo.cancel();
        } else if (tool == mainHand) {
            callbackInfo.cancel();
        }
    }
}
