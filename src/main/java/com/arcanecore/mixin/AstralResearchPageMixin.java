package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;
import thaumcraft.client.gui.GuiResearchPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GuiResearchPage.class, remap = false)
public abstract class AstralResearchPageMixin {
    @org.spongepowered.asm.mixin.injection.Inject(
            method = "drawRequirements",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"),
            require = 0,
            remap = false
    )
    private void arcaneCore$fixTransmutationRequirementIcon(
            int x, int mouseX, int mouseY,
            thaumcraft.api.research.ResearchStage stage,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
        if (stage == null || stage.getResearch() == null) {
            return;
        }
        String[] requirements = stage.getResearch();
        String[] icons = stage.getResearchIcon();
        String[] normalized = icons == null
                ? new String[requirements.length]
                : java.util.Arrays.copyOf(icons, Math.max(icons.length, requirements.length));
        boolean changed = false;
        for (int index = 0; index < requirements.length; index++) {
            String requirement = requirements[index];
            boolean starMetal = requirement != null
                    && requirement.contains(AstralResearchCategoryRegistration.STAR_METAL_ORE_RESEARCH_KEY);
            boolean magma = requirement != null
                    && requirement.contains(AstralResearchCategoryRegistration.BLOCK_TRANSFORMATION_RESEARCH_KEY);
            String expectedIcon = starMetal
                    ? AstralResearchCategoryRegistration.STAR_METAL_INGOT_ICON
                    : magma ? AstralResearchCategoryRegistration.MAGMA_BLOCK_ICON : null;
            if (expectedIcon != null && !expectedIcon.equals(normalized[index])) {
                // researchIcon is a texture ResourceLocation, not an item id;
                // use the native texture of the item represented by the requirement.
                normalized[index] = expectedIcon;
                changed = true;
            }
        }
        if (changed || icons == null || icons.length < requirements.length) {
            stage.setResearchIcon(normalized);
        }
    }
    @Redirect(
            method = "drawRequirements",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/text/translation/I18n;func_74838_a(Ljava/lang/String;)Ljava/lang/String;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private static String arcaneCore$localizeRequirement(String key) {
        String internal = key;
        if (internal != null && internal.startsWith("research.")) {
            internal = internal.substring("research.".length());
        }
        if (internal != null && internal.endsWith(".name")) {
            internal = internal.substring(0, internal.length() - 5);
        }
        if (internal != null && internal.endsWith(".text")) {
            internal = internal.substring(0, internal.length() - 5);
        }
        String localized = AstralResearchCategoryRegistration.localizedRequirementText(internal);
        if (localized != null) {
            return localized;
        }
        return I18n.translateToLocal(key);
    }
    @Redirect(
            method = "drawRequirements",
            at = @At(
                    value = "INVOKE",
                    target = "Lthaumcraft/api/research/ResearchEntry;getLocalizedName()Ljava/lang/String;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private static String arcaneCore$localizeCraftMarkerName(
            thaumcraft.api.research.ResearchEntry entry) {
        if (entry != null) {
            String localized = AstralResearchCategoryRegistration.localizedRequirementText(entry.getKey());
            if (localized != null) {
                return localized;
            }
            return entry.getLocalizedName();
        }
        return "";
    }
}
