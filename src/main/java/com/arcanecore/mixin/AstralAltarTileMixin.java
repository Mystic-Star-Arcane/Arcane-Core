package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchCraftProgression;
import hellfirepvp.astralsorcery.common.tile.TileAltar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Detects completion of Astral Sorcery altar tasks without changing Astral Sorcery. */
@Mixin(value = TileAltar.class, remap = false)
public abstract class AstralAltarTileMixin {
    @Unique
    private Object arcaneCore$previousAltarTask;

    @Inject(method = {"update", "updateEntity"}, at = @At("HEAD"), require = 0, remap = false)
    private void arcaneCore$trackAltarTask(CallbackInfo callbackInfo) {
        Object current = AstralResearchCraftProgression.findAltarTask(this);
        if (arcaneCore$previousAltarTask != null
                && current != arcaneCore$previousAltarTask) {
            AstralResearchCraftProgression.onAltarCrafted(arcaneCore$previousAltarTask);
        }
        arcaneCore$previousAltarTask = current;
    }
}
