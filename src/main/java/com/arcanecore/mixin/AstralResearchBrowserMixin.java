package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration;
import com.arcanecore.compat.astralsorcery.AstralResearchProgression;
import net.minecraft.client.Minecraft;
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
    private static String selectedCategory;

    @Shadow(remap = false)
    public abstract void updateResearch();


    @org.spongepowered.asm.mixin.Unique
    private static boolean arcaneCore$defaultCategoryInitialized;

    @org.spongepowered.asm.mixin.Unique
    private static String arcaneCore$lastSelectedCategory;

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "updateResearch",
            at = @org.spongepowered.asm.mixin.injection.At("RETURN"))
    private void arcaneCore$selectBasicsOnFirstOpen(
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!arcaneCore$defaultCategoryInitialized) {
            if (thaumcraft.api.research.ResearchCategories.getResearchCategory("BASICS") != null) {
                selectedCategory = "BASICS";
            }
            arcaneCore$defaultCategoryInitialized = true;
        }
        if (selectedCategory != null && !selectedCategory.isEmpty()) {
            arcaneCore$lastSelectedCategory = selectedCategory;
        }
        arcaneCore$restoreAndFilterResearchList();
    }
    @Shadow(remap = false)
    private ResearchEntry currentHighlight;

    @Shadow(remap = false)
    private EntityPlayer player;

    @Shadow(remap = false)
    private java.util.LinkedList<ResearchEntry> research;

    @org.spongepowered.asm.mixin.Unique
    private java.util.LinkedList<ResearchEntry> arcaneCore$allResearch =
            new java.util.LinkedList<ResearchEntry>();

    @org.spongepowered.asm.mixin.Unique
    private String arcaneCore$researchSnapshotCategory;

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "updateResearch",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"),
            require = 0,
            remap = false
    )
    private void arcaneCore$resetResearchSnapshot(
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
        arcaneCore$allResearch.clear();
        arcaneCore$researchSnapshotCategory = null;
    }

    private EntityPlayer arcaneCore$clientPlayer() {
        EntityPlayer clientPlayer = Minecraft.getMinecraft().player;
        return clientPlayer == null ? player : clientPlayer;
    }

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
    private int arcaneCore$displayDiscoveryAsNotStarted(IPlayerKnowledge knowledge, String key) {
        int stage = knowledge.getResearchStage(key);
        ResearchEntry entry = thaumcraft.api.research.ResearchCategories.getResearch(key);
        if (entry != null && AstralResearchCategoryRegistration.CATEGORY.equals(entry.getCategory())) {
            if (knowledge.isResearchComplete(key)) {
                return 2;
            }
            return stage <= 0 ? 0 : 1;
        }
        return stage;
    }

    @Redirect(
            method = "func_73863_a",
            at = @At(
                    value = "INVOKE",
                    target = "Lthaumcraft/api/research/ResearchStage;getResearchIcon()[Ljava/lang/String;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private String[] arcaneCore$normalizeResearchIcon(thaumcraft.api.research.ResearchStage stage) {
        String[] icons = stage.getResearchIcon();
        String[] research = stage.getResearch();
        int required = research == null ? 0 : research.length;
        if (icons == null || icons.length != required) {
            String[] normalized = new String[required];
            if (icons != null) {
                System.arraycopy(icons, 0, normalized, 0, Math.min(icons.length, normalized.length));
            }
            return normalized;
        }
        return icons;
    }

    @Inject(method = "func_73864_a", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$blockLockedResearch(int mouseX, int mouseY, int button, CallbackInfo callbackInfo) {
        if (currentHighlight != null
                && AstralResearchProgression.isAstralResearch(currentHighlight)
                && !AstralResearchProgression.canOpen(arcaneCore$clientPlayer(), currentHighlight)) {
            callbackInfo.cancel();
        }
    }

    /**
     * Thaumcraft hides a child when any parent is hidden, even if the child
     * was delivered directly by a knowledge-share scroll. Let only those
     * explicitly delivered Astral entries bypass that display-only parent
     * walk; ordinary Astral research keeps its normal prerequisite visibility.
     */
    @Inject(method = "isVisible", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$showSharedAstralResearch(ResearchEntry entry,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> callbackInfo) {
        if (entry != null && AstralResearchProgression.isAstralResearch(entry)
                && AstralResearchProgression.canOpen(arcaneCore$clientPlayer(), entry)) {
            // canOpen includes the per-player share-granted marker. It also
            // permits natively completed entries without changing the normal
            // rule for unshared, incomplete research.
            if (com.arcanecore.compat.astralsorcery.AstralKnowledgeShareCompat
                    .wasGrantedByShare(arcaneCore$clientPlayer(), entry.getKey())) {
                callbackInfo.setReturnValue(true);
            }
        }
    }

    /** Treat a directly shared entry as openable for its visual state as well. */
    @Inject(method = "canUnlockResearch", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$allowSharedAstralResearch(ResearchEntry entry,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> callbackInfo) {
        if (entry != null && AstralResearchProgression.isAstralResearch(entry)
                && com.arcanecore.compat.astralsorcery.AstralKnowledgeShareCompat
                .wasGrantedByShare(arcaneCore$clientPlayer(), entry.getKey())) {
            callbackInfo.setReturnValue(true);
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
        if (entry != null && entry.getKey() != null
                && entry.getKey().startsWith("ARCANECORE_ASTRAL_")) {
            return;
        }
        if (!AstralResearchProgression.shouldRenderIcon(arcaneCore$clientPlayer(), entry)) {
            return;
        }
        GuiResearchBrowser.drawResearchIcon(entry, iconX, iconY, zLevel, blackAndWhite);
    }
    @Redirect(
            method = "func_73863_a",
            at = @At(
                    value = "INVOKE",
                    target = "Lthaumcraft/api/research/ResearchEntry;getStages()[Lthaumcraft/api/research/ResearchStage;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private thaumcraft.api.research.ResearchStage[] arcaneCore$displayTwoAstralStages(
            ResearchEntry entry) {
        if (entry == null) {
            return null;
        }
        thaumcraft.api.research.ResearchStage[] stages = entry.getStages();
        if (AstralResearchCategoryRegistration.CATEGORY.equals(entry.getCategory())
                && stages != null && stages.length > 2) {
            return java.util.Arrays.copyOf(stages, 2);
        }
        return stages;
    }
    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "func_73863_a",
            at = @org.spongepowered.asm.mixin.injection.At(
                    value = "INVOKE",
                    target = "Lthaumcraft/client/lib/UtilsFX;drawCustomTooltip(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/gui/FontRenderer;Ljava/util/List;III)V",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private void arcaneCore$normalizeResearchStageTooltip(
            net.minecraft.client.gui.GuiScreen gui,
            net.minecraft.client.gui.FontRenderer font,
            java.util.List<String> text,
            int x,
            int y,
            int z) {
        if (text != null) {
            String stageMarker = net.minecraft.util.text.translation.I18n.translateToLocal("tc.research.stage");
            for (int index = 0; index < text.size(); index++) {
                String line = text.get(index);
                if (line == null || stageMarker == null || !line.contains(stageMarker)) {
                    continue;
                }
                int slash = line.indexOf('/');
                if (slash < 0 || slash + 1 >= line.length()
                        || !Character.isDigit(line.charAt(slash + 1))) {
                    continue;
                }
                int end = slash + 1;
                while (end < line.length() && Character.isDigit(line.charAt(end))) {
                    end++;
                }
                text.set(index, line.substring(0, slash) + line.substring(end));
            }
        }
        thaumcraft.client.lib.UtilsFX.drawCustomTooltip(gui, font, text, x, y, z);
    }


    @org.spongepowered.asm.mixin.injection.Inject(
            method = "genResearchBackgroundZoomable",
            at = @org.spongepowered.asm.mixin.injection.At("RETURN"),
            require = 0,
            remap = false
    )
    private void arcaneCore$clearLockedAstralHighlight(
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
        if (currentHighlight != null
                && AstralResearchProgression.isAstralResearch(currentHighlight)
                && !AstralResearchProgression.shouldRenderIcon(arcaneCore$clientPlayer(), currentHighlight)) {
            currentHighlight = null;
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "func_73866_w_",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"),
            require = 0,
            remap = false
    )
    private void arcaneCore$selectBasicsOnOpen(
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
        if (!arcaneCore$defaultCategoryInitialized) {
            if (thaumcraft.api.research.ResearchCategories.getResearchCategory("BASICS") != null) {
                selectedCategory = "BASICS";
            }
            arcaneCore$defaultCategoryInitialized = true;
        } else if (arcaneCore$lastSelectedCategory != null
                && thaumcraft.api.research.ResearchCategories.getResearchCategory(
                arcaneCore$lastSelectedCategory) != null) {
            selectedCategory = arcaneCore$lastSelectedCategory;
        }
        updateResearch();
    }

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "genResearchBackgroundZoomable",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"),
            require = 0,
            remap = false
    )
    private void arcaneCore$filterHiddenResearchList(
            int mouseX,
            int mouseY,
            float partialTicks,
            int locX,
            int locY,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
        arcaneCore$restoreAndFilterResearchList();
    }

    @org.spongepowered.asm.mixin.Unique
    private void arcaneCore$restoreAndFilterResearchList() {
        if (research == null) {
            return;
        }
        String category = selectedCategory;
        if (arcaneCore$allResearch.isEmpty()
                || !java.util.Objects.equals(arcaneCore$researchSnapshotCategory, category)) {
            // On a category change the live list is the fresh, unfiltered
            // vanilla list. Take a new snapshot before hiding anything.
            arcaneCore$allResearch.clear();
            arcaneCore$allResearch.addAll(research);
            arcaneCore$researchSnapshotCategory = category;
        } else {
            // Rendering removes hidden entries from the live list. Restore
            // the snapshot so a newly completed prerequisite can reveal the
            // entry without reopening the research GUI.
            research.clear();
            research.addAll(arcaneCore$allResearch);
        }

        java.util.Iterator<ResearchEntry> auxiliaryIterator = research.iterator();
        while (auxiliaryIterator.hasNext()) {
            ResearchEntry entry = auxiliaryIterator.next();
            if (entry != null && entry.getKey() != null
                    && entry.getKey().startsWith("ARCANECORE_ASTRAL_")) {
                auxiliaryIterator.remove();
            }
        }

        java.util.Iterator<ResearchEntry> iterator = research.iterator();
        while (iterator.hasNext()) {
            ResearchEntry entry = iterator.next();
            if (AstralResearchProgression.isAstralResearch(entry)
                    && !AstralResearchProgression.shouldRenderIcon(
                    arcaneCore$clientPlayer(), entry)) {
                iterator.remove();
            }
        }
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "func_73864_a",
            at = @org.spongepowered.asm.mixin.injection.At(
                    value = "INVOKE",
                    target = "Lthaumcraft/api/capabilities/ThaumcraftCapabilities;knowsResearch(Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private boolean arcaneCore$knowsAstralResearch(
            EntityPlayer targetPlayer,
            String key) {
        ResearchEntry entry = thaumcraft.api.research.ResearchCategories.getResearch(key);
        if (AstralResearchProgression.isAstralResearch(entry) && targetPlayer != null) {
            if (!AstralResearchProgression.shouldRenderIcon(targetPlayer, entry)) {
                return false;
            }
        }
        return thaumcraft.api.capabilities.ThaumcraftCapabilities.knowsResearch(targetPlayer, key);
    }
}
