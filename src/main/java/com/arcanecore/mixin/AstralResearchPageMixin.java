package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration;
import net.minecraft.util.text.translation.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "thaumcraft.client.gui.GuiResearchPage", remap = false)
public abstract class AstralResearchPageMixin {
    @Redirect(
            method = "drawRequirements",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/text/translation/I18n;format(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private static String arcaneCore$localizeRequirement(String key, Object[] args) {
        if (key != null && key.startsWith("research.")) {
            String internal = key.substring("research.".length());
            if (internal.endsWith(".name")) internal = internal.substring(0, internal.length() - 5);
            String localized = AstralResearchCategoryRegistration.localizedRequirementKey(internal);
            if (localized != null) return I18n.format(localized, args);
        }
        return I18n.format(key, args);
    }
}
