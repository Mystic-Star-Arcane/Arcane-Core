package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchProgression;
import com.arcanecore.compat.astralsorcery.AstralKnowledgeShareCompat;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thaumcraft.common.lib.research.ResearchManager;

/** Prevents Astral action research from completing before its real action. */
@Mixin(value = ResearchManager.class, remap = false)
public abstract class AstralResearchManagerMixin {
    /**
     * A knowledge-share book and the normal Thaumcraft command both finish
     * research through this method.  Once an imported ASTRALSORCERY entry is
     * complete, mirror its matching native Astral progression as well.
     */
    @Inject(method = "completeResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z",
            at = @At("RETURN"), require = 0, remap = false)
    private static void arcaneCore$syncNativeResearch(EntityPlayer player, String key,
            CallbackInfoReturnable<Boolean> callback) {
        AstralKnowledgeShareCompat.syncNativeProgressionFromResearch(player, key);
    }

    @Inject(method = "completeResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;Z)Z",
            at = @At("RETURN"), require = 0, remap = false)
    private static void arcaneCore$syncNativeResearchWithFlag(EntityPlayer player, String key,
            boolean sync, CallbackInfoReturnable<Boolean> callback) {
        AstralKnowledgeShareCompat.syncNativeProgressionFromResearch(player, key);
    }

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

    /** Page/pop-up progression can only start an action research. */
    @Inject(method = "progressResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$gateActionProgress(EntityPlayer player, String key,
            boolean flag, CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)
                && !AstralResearchProgression.hasActionCompleted(player, key)) {
            callback.setReturnValue(AstralResearchProgression.beginResearch(player, key));
        }
    }

    /** A completion request is valid only after the craft/scan observer fired. */
    @Inject(method = "completeResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$gateActionCompletion(EntityPlayer player, String key,
            CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)
                && !AstralResearchProgression.hasActionCompleted(player, key)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "completeResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcaneCore$gateActionCompletionWithFlag(EntityPlayer player, String key,
            boolean flag, CallbackInfoReturnable<Boolean> callback) {
        if (AstralResearchProgression.isActionResearch(key)
                && !AstralResearchProgression.hasActionCompleted(player, key)) {
            callback.setReturnValue(false);
        }
    }
}
