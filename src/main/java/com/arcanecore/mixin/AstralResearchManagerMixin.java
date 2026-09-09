package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchProgression;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thaumcraft.common.lib.research.ResearchManager;

/**
 * Prevents Thaumcraft's generic page-click progression from completing Astral
 * action research. Those entries are completed only by their actual craft or
 * scan action in AstralResearchProgression/AstralResearchCraftProgression.
 */
@Mixin(value = ResearchManager.class, remap = false)
public abstract class AstralResearchManagerMixin {
    /**
     * The research GUI uses the one-argument progression method. Native
     * completion uses the boolean overload internally, so leave that method
     * untouched; otherwise a real craft/scan completion would be swallowed.
     */
    @Inject(method = "progressResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$blockActionPageProgress(EntityPlayer player, String key,
            CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)) {
            callback.setReturnValue(AstralResearchProgression.beginResearch(player, key));
        }
    }

    /**
     * Some Thaumcraft entry points call the three-argument overload directly
     * (notably startResearchWithPopup and completeResearch). Keep those paths
     * action-gated too. A real completion call must return false while its
     * craft/scan has not happened; returning true here would make
     * completeResearch loop forever on the newly-started research.
     */
    @Inject(method = "progressResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$gateActionProgress(EntityPlayer player, String key,
            boolean flag, CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)
                && !AstralResearchProgression.hasActionCompleted(player, key)) {
            if (arcaneCore$isNativeCompletionCall()) {
                callback.setReturnValue(false);
            } else {
                callback.setReturnValue(AstralResearchProgression.beginResearch(player, key));
            }
        }
    }

    private static boolean arcaneCore$isNativeCompletionCall() {
        for (StackTraceElement element : Thread.currentThread().getStackTrace()) {
            if (ResearchManager.class.getName().equals(element.getClassName())
                    && element.getMethodName().startsWith("completeResearch")) {
                return true;
            }
        }
        return false;
    }
}
