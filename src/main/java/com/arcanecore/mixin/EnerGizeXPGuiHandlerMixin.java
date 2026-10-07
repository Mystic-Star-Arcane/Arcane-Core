package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Opens the original EnerGizeXP container and GUI for Ultimate. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.handler.XpConvGuiHandler", remap = false)
public abstract class EnerGizeXPGuiHandlerMixin {
    @Inject(
            method = "getServerGuiElement(ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Ljava/lang/Object;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$openUltimateServerGui(
            int id, EntityPlayer player, World world, int x, int y, int z,
            CallbackInfoReturnable<Object> callbackInfo) {
        if (id == 3) {
            TileEntity tile = world.getTileEntity(new BlockPos(x, y, z));
            if (EnerGizeXPConvertorCompat.isXpTile(tile)) {
                callbackInfo.setReturnValue(
                        EnerGizeXPConvertorCompat.createServerContainer(player, tile));
            }
        }
    }

    @Inject(
            method = "getClientGuiElement(ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Ljava/lang/Object;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$openUltimateClientGui(
            int id, EntityPlayer player, World world, int x, int y, int z,
            CallbackInfoReturnable<Object> callbackInfo) {
        if (id == 3) {
            TileEntity tile = world.getTileEntity(new BlockPos(x, y, z));
            if (EnerGizeXPConvertorCompat.isXpTile(tile)) {
                callbackInfo.setReturnValue(
                        EnerGizeXPConvertorCompat.createClientGui(player, tile));
            }
        }
    }
}
