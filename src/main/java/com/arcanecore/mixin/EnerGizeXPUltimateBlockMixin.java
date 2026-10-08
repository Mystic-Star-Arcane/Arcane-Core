package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives the extra registered block its Ultimate tile configuration. */
@Pseudo
@Mixin(targets = EnerGizeXPConvertorCompat.XP_BLOCK_CLASS, remap = false)
public abstract class EnerGizeXPUltimateBlockMixin {
    @Inject(
            method = "func_180642_a(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                    + "Lnet/minecraft/util/EnumFacing;FFFI"
                    + "Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/block/state/IBlockState;",
            at = @At("RETURN"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$setUltimatePlacementFacing(
            World world, BlockPos pos, EnumFacing clickedFace,
            float hitX, float hitY, float hitZ, int meta,
            EntityLivingBase placer,
            CallbackInfoReturnable<IBlockState> callbackInfo) {
        if (placer == null
                || !EnerGizeXPConvertorCompat.isUltimateBlock((Block) (Object) this)) {
            return;
        }

        IBlockState state = callbackInfo.getReturnValue();
        if (state == null) {
            return;
        }

        for (IProperty<?> property : state.getPropertyKeys()) {
            if (!"facing".equals(property.getName())) {
                continue;
            }
            @SuppressWarnings({"rawtypes", "unchecked"})
            IProperty<EnumFacing> facingProperty = (IProperty) property;
            EnumFacing facing = placer.getHorizontalFacing().getOpposite();
            if (facingProperty.getAllowedValues().contains(facing)) {
                callbackInfo.setReturnValue(state.withProperty(facingProperty, facing));
            }
            return;
        }
    }

    @Inject(
            method = "func_149915_a(Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$createUltimateTile(
            World world, int meta, CallbackInfoReturnable<TileEntity> callbackInfo) {
        if (EnerGizeXPConvertorCompat.isUltimateBlock((Block) (Object) this)) {
            TileEntity tile = EnerGizeXPConvertorCompat.createUltimateTile();
            if (tile != null) {
                callbackInfo.setReturnValue(tile);
            }
        }
    }
}
