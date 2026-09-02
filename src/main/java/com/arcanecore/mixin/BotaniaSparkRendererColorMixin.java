package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaSparkColorAccess;
import com.arcanecore.botania.BotaniaSparkColorSupport;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tints ordinary mana sparks with their selected network color. */
@Pseudo
@Mixin(targets = "vazkii.botania.client.render.entity.RenderSparkBase", remap = false)
public abstract class BotaniaSparkRendererColorMixin {
    @Unique
    private Entity arcaneCore$renderingEntity;

    @Inject(method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V", at = @At("HEAD"), remap = false)
    private void arcaneCore$captureEntity(Entity entity, double x, double y, double z,
                                           float yaw, float partialTicks, CallbackInfo ci) {
        arcaneCore$renderingEntity = entity;
    }

    @Inject(method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V", at = @At("RETURN"), remap = false)
    private void arcaneCore$clearEntity(Entity entity, double x, double y, double z,
                                         float yaw, float partialTicks, CallbackInfo ci) {
        arcaneCore$renderingEntity = null;
    }

    @Redirect(
            method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GlStateManager;color(FFFF)V",
                    ordinal = 0,
                    remap = false
            ),
            remap = false
    )
    private void arcaneCore$colorSpark(float red, float green, float blue, float alpha) {
        if (arcaneCore$renderingEntity instanceof BotaniaSparkColorAccess) {
            final int color = BotaniaSparkColorSupport.getNetworkColor(
                    ((BotaniaSparkColorAccess) arcaneCore$renderingEntity).arcaneCore$getNetwork());
            GlStateManager.color(
                    ((color >> 16) & 255) / 255F,
                    ((color >> 8) & 255) / 255F,
                    (color & 255) / 255F,
                    alpha);
        } else {
            GlStateManager.color(red, green, blue, alpha);
        }
    }
}
