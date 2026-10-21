package com.arcanecore.mixin;

import com.arcanecore.compat.thaumcraft.ArcaneFluxRiftControl;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import thaumcraft.common.entities.EntityFluxRift;

/** Removes Thaumcraft's hard-coded 100-point natural growth ceiling. */
@Mixin(value = EntityFluxRift.class, remap = false)
public abstract class ThaumcraftNaturalRiftGrowthMixin {
    @Redirect(
            method = "func_70071_h_",
            at = @At(value = "INVOKE",
                    target = "Lthaumcraft/common/entities/EntityFluxRift;"
                            + "getRiftSize()I",
                    ordinal = 6),
            remap = false)
    private int arcaneCore$naturalGrowthLimit(EntityFluxRift rift) {
        return ArcaneFluxRiftControl.MAX_SIZE;
    }
}



