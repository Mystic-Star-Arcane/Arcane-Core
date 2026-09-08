package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration;
import thaumcraft.api.research.ResearchEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ResearchEntry.class, remap = false)
public abstract class AstralResearchEntryMixin {
    @Inject(method = "getLocalizedName", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void arcaneCore$formatAstralRequirementName(CallbackInfoReturnable<String> callbackInfo) {
        ResearchEntry entry = (ResearchEntry) (Object) this;
        String localized = AstralResearchCategoryRegistration.localizedRequirementText(entry.getKey());
        if (localized != null && !localized.isEmpty()) {
            callbackInfo.setReturnValue(localized);
        }
    }
}

