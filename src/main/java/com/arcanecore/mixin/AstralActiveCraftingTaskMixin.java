package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCraftProgression;
import hellfirepvp.astralsorcery.common.crafting.altar.ActiveCraftingTask;
import hellfirepvp.astralsorcery.common.tile.TileAltar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the exact tick in which an Astral altar task reaches completion. */
@Mixin(value = ActiveCraftingTask.class, remap = false)
public abstract class AstralActiveCraftingTaskMixin {
    @Inject(method = "tick", at = @At("TAIL"), require = 1, remap = false)
    private void arcaneCore$observeCompletedTask(TileAltar altar,
                                                   CallbackInfoReturnable<Boolean> callbackInfo) {
        if (callbackInfo.getReturnValueZ()
                && AstralResearchCraftProgression.isTaskFinished(this)) {
            AstralResearchCraftProgression.onAltarCrafted(altar, this);
        }
    }
}
