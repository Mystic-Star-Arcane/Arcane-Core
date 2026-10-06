package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralKnowledgeShareCompat;
import hellfirepvp.astralsorcery.common.data.research.PlayerProgress;
import hellfirepvp.astralsorcery.common.item.ItemKnowledgeShare;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extends Astral Sorcery's knowledge share scroll with its Thaumcraft chapter. */
@Mixin(value = ItemKnowledgeShare.class, remap = false)
public abstract class AstralKnowledgeShareMixin {
    @Inject(method = "setKnowledge", at = @At("RETURN"), remap = false, require = 1)
    private void arcaneCore$captureThaumcraftAstralResearch(
            ItemStack stack, EntityPlayer player, PlayerProgress progress, CallbackInfo callbackInfo) {
        AstralKnowledgeShareCompat.capture(stack, player, progress);
    }

    @Inject(method = "tryGiveKnowledge", at = @At("TAIL"), remap = false, require = 1)
    private void arcaneCore$applyThaumcraftAstralResearch(
            ItemStack stack, EntityPlayer player, CallbackInfo callbackInfo) {
        AstralKnowledgeShareCompat.apply(stack, player);
    }

    /**
     * The creative-tab full scroll returns through Astral Sorcery's special
     * branch and has no knowledgeTag.  Run the compatibility unlock before
     * that branch returns, using the same recursive Thaumcraft grant path as
     * the established knowledge-share book implementation.
     */
    @Inject(method = "tryGiveKnowledge", at = @At("HEAD"), remap = false, require = 1)
    private void arcaneCore$applyCreativeAstralResearch(
            ItemStack stack, EntityPlayer player, CallbackInfo callbackInfo) {
        AstralKnowledgeShareCompat.applyCreativeFullUnlock(stack, player);
    }
}
