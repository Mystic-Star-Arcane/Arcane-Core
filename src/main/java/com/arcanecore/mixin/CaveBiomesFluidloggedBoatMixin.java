package com.arcanecore.mixin;

import net.minecraft.entity.item.EntityBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Direct port of Farmers-Future-Delight's negative-height boat fix.
 *
 * <p>EntityBoat.checkInWater uses Double.MIN_VALUE as the initial maximum
 * water level. That value is positive, so real water levels below Y=0 lose
 * the max comparison and the vanilla buoyancy path treats the boat as out
 * of water. Only this sentinel is changed; the original 1.12.2 water and
 * buoyancy formulas remain untouched.</p>
 */
@Mixin(value = EntityBoat.class, remap = false)
public abstract class CaveBiomesFluidloggedBoatMixin {
    @ModifyConstant(
            method = {"checkInWater", "func_184446_u"},
            constant = @Constant(doubleValue = Double.MIN_VALUE),
            require = 0,
            remap = false
    )
    private double arcaneCore$negativeWaterLevelSentinel(double original) {
        return Double.NEGATIVE_INFINITY;
    }
}
