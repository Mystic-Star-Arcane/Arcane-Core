package com.arcanecore.mixin;

import net.minecraft.block.state.IBlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

/**
 * Direct Mixin port of Farmers-Future-Delight's Fluidlogged-API fix.
 *
 * <p>Fluidlogged's level lookup must reject an empty FluidState before it
 * reads a level. This prevents an empty CaveBiomesAPI negative-height page
 * from becoming a fake level-0 fluid at the vanilla height boundary.</p>
 */
@Pseudo
@Mixin(targets = "git.jbredwards.fluidlogged_api.api.util.FluidState",
        remap = false, priority = 2000)
public abstract class CavesNotCliffsFluidStateMixin {
    private static volatile Method arcaneCore$fluidStateOf;
    private static volatile Method arcaneCore$isEmptyMethod;

    @Inject(
            method = "lambda$buildFluidLevelLookup$0(Lnet/minecraft/block/state/IBlockState;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private static void arcaneCore$rejectEmptyFluidState(IBlockState state,
            CallbackInfoReturnable<Boolean> cir) {
        if (arcaneCore$isEmpty(state)) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }

    private static boolean arcaneCore$isEmpty(IBlockState state) {
        if (state == null) {
            return true;
        }
        try {
            Method of = arcaneCore$fluidStateOf;
            Method empty = arcaneCore$isEmptyMethod;
            if (of == null || empty == null) {
                Class<?> type = Class.forName(
                        "git.jbredwards.fluidlogged_api.api.util.FluidState");
                of = type.getMethod("of", IBlockState.class);
                empty = type.getMethod("isEmpty");
                of.setAccessible(true);
                empty.setAccessible(true);
                arcaneCore$fluidStateOf = of;
                arcaneCore$isEmptyMethod = empty;
            }
            Object fluidState = of.invoke(null, state);
            return Boolean.TRUE.equals(empty.invoke(fluidState));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
