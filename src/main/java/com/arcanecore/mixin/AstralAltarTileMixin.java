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
    @Unique
    private boolean arcaneCore$processedAltarTask;

    @Inject(method = "update", at = @At("TAIL"), require = 1, remap = false)
    private void arcaneCore$trackAltarTask(CallbackInfo callbackInfo) {
        Object current = AstralResearchCraftProgression.findAltarTask(this);
        if (arcaneCore$previousAltarTask != null && !arcaneCore$processedAltarTask
                && (current != arcaneCore$previousAltarTask
                || AstralResearchCraftProgression.isTaskFinished(arcaneCore$previousAltarTask))) {
            AstralResearchCraftProgression.onAltarCrafted(this, arcaneCore$previousAltarTask);
            arcaneCore$processedAltarTask = true;
        }
        if (current != arcaneCore$previousAltarTask) {
            arcaneCore$processedAltarTask = false;
        }
        arcaneCore$previousAltarTask = current;
    }
}
