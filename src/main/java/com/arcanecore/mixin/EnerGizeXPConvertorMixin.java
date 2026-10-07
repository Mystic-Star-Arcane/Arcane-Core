package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replaces EnerGizeXP's XP-orb implementation with direct XP and fluid output. */
@Pseudo
@Mixin(targets = EnerGizeXPConvertorCompat.TILE_ENTITY_CLASS, remap = false)
public abstract class EnerGizeXPConvertorMixin {
    @Inject(
            method = "func_73660_a()V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$updateConvertor(CallbackInfo callbackInfo) {
        if (EnerGizeXPConvertorCompat.update((TileEntity) (Object) this)) {
            callbackInfo.cancel();
        }
    }

    @Inject(
            method = "extractXpToPlayer(Lnet/minecraft/entity/player/EntityPlayer;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$extractDirectly(EntityPlayer player, CallbackInfo callbackInfo) {
        if (EnerGizeXPConvertorCompat.extractToPlayer((TileEntity) (Object) this, player)) {
            callbackInfo.cancel();
        }
    }

    @Inject(
            method = "getCapability(Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Ljava/lang/Object;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$wrapFluidCapability(
            Capability<?> capability, EnumFacing facing, CallbackInfoReturnable<Object> callbackInfo) {
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
            TileEntity tile = (TileEntity) (Object) this;
            Object tank = EnerGizeXPConvertorCompat.getTank(tile);
            Object handler = EnerGizeXPConvertorCompat.wrapFluidHandler(tile, tank);
            if (handler != null) {
                callbackInfo.setReturnValue(handler);
            }
        }
    }

    @Inject(
            method = "func_145839_a(Lnet/minecraft/nbt/NBTTagCompound;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private void arcaneCore$readLevelQueue(NBTTagCompound tag, CallbackInfo callbackInfo) {
        EnerGizeXPConvertorCompat.readState((TileEntity) (Object) this, tag);
    }

    @Inject(
            method = "func_189515_b(Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private void arcaneCore$writeLevelQueue(
            NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> callbackInfo) {
        EnerGizeXPConvertorCompat.writeState((TileEntity) (Object) this, tag);
    }
}
