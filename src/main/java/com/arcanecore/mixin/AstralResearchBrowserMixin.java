package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration;
import com.arcanecore.compat.astralsorcery.AstralResearchProgression;
import net.minecraft.entity.player.EntityPlayer;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.research.ResearchEntry;
import thaumcraft.client.gui.GuiResearchBrowser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforces Astral prerequisite locking in Thaumcraft's research browser. */
@Mixin(value = GuiResearchBrowser.class, remap = false)
public abstract class AstralResearchBrowserMixin {
    @Shadow(remap = false)
    private ResearchEntry currentHighlight;

    @Shadow(remap = false)
    private EntityPlayer player;

    /** Collapses the native in-progress marker for the binary discovery entry. */
    @Redirect(
            method = "func_73863_a",
            at = @At(
                    value = "INVOKE",
                    target = "Lthaumcraft/api/capabilities/IPlayerKnowledge;getResearchStage(Ljava/lang/String;)I",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private int arcaneCore$collapseDiscoveryStage(IPlayerKnowledge knowledge, String key) {
        int stage = knowledge.getResearchStage(key);
        if (AstralResearchCategoryRegistration.DISCOVERY_KEY.equals(key)
                && !knowledge.isResearchComplete(key)) {
            return 0;
        }
        return stage;
    }

    @Inject(method = "func_73864_a", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$blockLockedResearch(int mouseX, int mouseY, int button, CallbackInfo callbackInfo) {
        if (currentHighlight != null
                && AstralResearchProgression.isAstralResearch(currentHighlight)
                && !AstralResearchProgression.canOpen(player, currentHighlight)) {
            callbackInfo.cancel();
        }
    }

    @Redirect(
            method = "genResearchBackgroundZoomable",
            at = @At(
                    value = "INVOKE",
                    target = "Lthaumcraft/client/gui/GuiResearchBrowser;drawResearchIcon(Lthaumcraft/api/research/ResearchEntry;IIFZ)V",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private void arcaneCore$hideLockedIcon(ResearchEntry entry, int iconX, int iconY,
                                           float zLevel, boolean blackAndWhite) {
        if (AstralResearchProgression.shouldRenderIcon(player, entry)) {
            GuiResearchBrowser.drawResearchIcon(entry, iconX, iconY, zLevel, blackAndWhite);
        }
    }
}
