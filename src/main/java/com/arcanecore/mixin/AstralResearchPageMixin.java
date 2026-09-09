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
        if (key != null && key.contains("RESEARCHTRANSMUTATION_ORESNAME")) {
            return I18n.translateToLocal("arcane_core.astral.inventory_requirement.star_metal");
        }
        if (key != null && key.startsWith("research.")) {
            String internal = key.substring("research.".length());
            if (internal.endsWith(".name")) internal = internal.substring(0, internal.length() - 5);
            String localized = AstralResearchCategoryRegistration.localizedRequirementText(internal);
            if (localized != null) return localized;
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
            if (entry.getKey() != null && entry.getKey().contains("RESEARCHTRANSMUTATION_ORESNAME")) {
                return I18n.translateToLocal("arcane_core.astral.inventory_requirement.star_metal");
            }
            String key = entry.getKey();
if (key != null && key.startsWith(AstralResearchCategoryRegistration.INVENTORY_REQUIREMENT_PREFIX)) {
                String localized = AstralResearchCategoryRegistration.localizedRequirementText(key);
                if (localized != null) return localized;
            }
if (key != null && key.startsWith(AstralResearchCategoryRegistration.CRAFT_REQUIREMENT_PREFIX)) {
                String localized = AstralResearchCategoryRegistration.localizedRequirementText(key);
                if (localized != null) return localized;
            }
            return entry.getLocalizedName();
        }
        return "";
    }
}
