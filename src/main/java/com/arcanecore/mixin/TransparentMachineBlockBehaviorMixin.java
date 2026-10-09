package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives selected machine blocks the same non-opaque block semantics as AE2's Molecular Assembler. */
@Pseudo
@Mixin(targets = "net.minecraft.block.Block", remap = false, priority = 1800)
public abstract class TransparentMachineBlockBehaviorMixin {
    @Inject(
            method = "func_149730_j(Lnet/minecraft/block/state/IBlockState;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentIsFullBlock(
            IBlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(false);
        }
    }

    @Inject(
            method = "func_149686_d(Lnet/minecraft/block/state/IBlockState;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentIsFullCube(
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
    private void arcaneCore$transparentIsOpaqueCube(
            IBlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(false);
        }
    }

    @Inject(
            method = "func_149717_k(Lnet/minecraft/block/state/IBlockState;)I",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentLightOpacity(
            IBlockState state, CallbackInfoReturnable<Integer> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            // AE2 uses lightOpacity = 1.  Zero makes the block behave like air
            // for light propagation, while one keeps the block non-opaque
            // without changing the surrounding lighting too aggressively.
            callbackInfo.setReturnValue(1);
        }
    }

    @Inject(
            method = "getLightOpacity(Lnet/minecraft/block/state/IBlockState;"
                    + "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)I",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentWorldLightOpacity(
            IBlockState state, IBlockAccess world, BlockPos pos,
            CallbackInfoReturnable<Integer> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(1);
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

    @Inject(
            method = "doesSideBlockRendering(Lnet/minecraft/block/state/IBlockState;"
                    + "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;"
                    + "Lnet/minecraft/util/EnumFacing;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$transparentSideRendering(
            IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing face,
            CallbackInfoReturnable<Boolean> callbackInfo) {
        if (TransparentMachineBlockCompat.isTarget(state)) {
            callbackInfo.setReturnValue(false);
        }
    }
}
