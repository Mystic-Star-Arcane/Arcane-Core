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
    @Inject(method = "progressResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$blockActionProgress(EntityPlayer player, String key,
            CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)) {
            callback.setReturnValue(AstralResearchProgression.beginResearch(player, key));
        }
    }

    @Inject(method = "progressResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$blockActionProgressWithFlag(EntityPlayer player, String key,
            boolean flag, CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)) {
            callback.setReturnValue(AstralResearchProgression.beginResearch(player, key));
        }
    }

    @Inject(method = "completeResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$blockActionCompletion(EntityPlayer player, String key,
            CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "completeResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$blockActionCompletionWithFlag(EntityPlayer player, String key,
            boolean flag, CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)) {
            callback.setReturnValue(false);
        }
    }
}
