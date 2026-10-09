package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.IBlockAccess;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the AE2 Molecular Assembler semantics to AE2-based target blocks. */
@Pseudo
@Mixin(targets = "appeng.block.AEBaseBlock", remap = false, priority = 1800)
public abstract class TransparentAEBaseBlockBehaviorMixin {
    @Inject(
            method = "func_149721_r(Lnet/minecraft/block/state/IBlockState;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentNormalCube(
            IBlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(false);
        }
    }

    @Inject(
            method = "func_149662_c(Lnet/minecraft/block/state/IBlockState;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentOpaqueCube(
            IBlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(false);
        }
    }

    @Inject(
            method = "isNormalCube(Lnet/minecraft/block/state/IBlockState;"
                    + "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentWorldNormalCube(
            IBlockState state, IBlockAccess world, BlockPos pos,
            CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(false);
        }
    }
}
