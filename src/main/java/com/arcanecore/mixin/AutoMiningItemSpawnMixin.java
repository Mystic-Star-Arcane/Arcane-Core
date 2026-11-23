package com.arcanecore.mixin;

import com.arcanecore.compat.xray.AutoMiningDrops;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Early vanilla hook, inert until an automatic harvest has been confirmed on the server. */
@Mixin(value = World.class, remap = false)
public abstract class AutoMiningItemSpawnMixin {
    @Inject(method = {"spawnEntity(Lnet/minecraft/entity/Entity;)Z", "func_72838_d(Lnet/minecraft/entity/Entity;)Z"},
            at = @At("HEAD"), remap = false)
    private void arcaneCore$autoMiningItemPosition(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        World world = (World) (Object) this;
        if (!world.isRemote && entity instanceof EntityItem) AutoMiningDrops.routeItem(world, entity);
    }
}
