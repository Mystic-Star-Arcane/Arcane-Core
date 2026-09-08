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
    @org.spongepowered.asm.mixin.Unique
    private boolean arcaneCore$craftNotificationSent;

    @Inject(method = "tick", at = @At("TAIL"), require = 1, remap = false)
    private void arcaneCore$observeCompletedTask(TileAltar altar,
                                                   CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!arcaneCore$craftNotificationSent && callbackInfo.getReturnValueZ()
                && AstralResearchCraftProgression.isTaskFinished(this)
                && AstralResearchCraftProgression.onAltarCrafted(altar, this)) {
            arcaneCore$craftNotificationSent = true;
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void arcaneCore$holdLockedAltarCraft(TileAltar altar,
            CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchCraftProgression.isAltarCraftingLocked((Object) (Object) this)) {
            callback.setReturnValue(false);
        }
    }
}
