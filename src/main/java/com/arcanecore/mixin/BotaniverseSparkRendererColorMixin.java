package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniverseSparkColorAccess;
import com.arcanecore.botania.BotaniverseSparkColorSupport;
import com.aeternal.botaniverse.client.render.entity.spark.alfheim.RenderSparkAlfheimBase;
import com.aeternal.botaniverse.client.render.entity.spark.asgard.RenderSparkAsgardBase;
import com.aeternal.botaniverse.client.render.entity.spark.muspelheim.RenderSparkMuspelheimBase;
import com.aeternal.botaniverse.client.render.entity.spark.nilfheim.RenderSparkBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/** Draws Botania 1.20-style colored network markers on Botaniverse sparks. */
@Mixin(value = {
        RenderSparkBase.class,
        RenderSparkMuspelheimBase.class,
        RenderSparkAlfheimBase.class,
        RenderSparkAsgardBase.class
}, remap = false)
public abstract class BotaniverseSparkRendererColorMixin {
    @Unique
    private static volatile TextureAtlasSprite arcaneCore$networkMarker;

    @Invoker(value = "renderIcon", remap = false)
    abstract void arcaneCore$invokeRenderIcon(Tessellator tessellator, TextureAtlasSprite icon);

    @Inject(
            method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/client/render/entity/spark/nilfheim/RenderSparkBase;renderIcon(Lnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
                    ordinal = 0, shift = At.Shift.AFTER, remap = false),
            remap = false, require = 0)
    private void arcaneCore$renderNilfheimMarker(Entity entity, double x, double y, double z,
                                                  float yaw, float partialTicks, CallbackInfo ci) {
        arcaneCore$renderMarker(entity, partialTicks);
    }

    @Inject(
            method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/client/render/entity/spark/muspelheim/RenderSparkMuspelheimBase;renderIcon(Lnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
                    ordinal = 0, shift = At.Shift.AFTER, remap = false),
            remap = false, require = 0)
    private void arcaneCore$renderMuspelheimMarker(Entity entity, double x, double y, double z,
                                                    float yaw, float partialTicks, CallbackInfo ci) {
        arcaneCore$renderMarker(entity, partialTicks);
    }

    @Inject(
            method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/client/render/entity/spark/alfheim/RenderSparkAlfheimBase;renderIcon(Lnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
                    ordinal = 0, shift = At.Shift.AFTER, remap = false),
            remap = false, require = 0)
    private void arcaneCore$renderAlfheimMarker(Entity entity, double x, double y, double z,
                                                 float yaw, float partialTicks, CallbackInfo ci) {
        arcaneCore$renderMarker(entity, partialTicks);
    }

    @Inject(
            method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/client/render/entity/spark/asgard/RenderSparkAsgardBase;renderIcon(Lnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
                    ordinal = 0, shift = At.Shift.AFTER, remap = false),
            remap = false, require = 0)
    private void arcaneCore$renderAsgardMarker(Entity entity, double x, double y, double z,
                                                float yaw, float partialTicks, CallbackInfo ci) {
        arcaneCore$renderMarker(entity, partialTicks);
    }

    @Unique
    private void arcaneCore$renderMarker(Entity entity, float partialTicks) {
        if (!(entity instanceof BotaniverseSparkColorAccess)) {
            return;
        }

        final TextureAtlasSprite marker = arcaneCore$getNetworkMarker();
        if (marker == null) {
            return;
        }

        final int color = BotaniverseSparkColorSupport.getNetworkColor(
                ((BotaniverseSparkColorAccess) entity).arcaneCore$getNetwork());
        final double time = entity.ticksExisted + partialTicks + (entity.getEntityId() * 13L);
        final float alpha = 0.1F + (entity.isInvisible() ? 0F : 0.8F);

        GlStateManager.pushMatrix();
        GlStateManager.translate(
                -0.02F + (float) Math.sin(time / 20.0) * 0.2F,
                0.24F + (float) Math.cos(time / 20.0) * 0.2F,
                0.005F);
        GlStateManager.scale(0.2F, 0.2F, 0.2F);
        GlStateManager.color(
                ((color >> 16) & 255) / 255F,
                ((color >> 8) & 255) / 255F,
                (color & 255) / 255F,
                alpha);
        arcaneCore$invokeRenderIcon(Tessellator.getInstance(), marker);
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.popMatrix();
    }

    @Unique
    private static TextureAtlasSprite arcaneCore$getNetworkMarker() {
        if (arcaneCore$networkMarker != null) {
            return arcaneCore$networkMarker;
        }

        try {
            final Class<?> iconsClass = Class.forName(
                    "vazkii.botania.client.core.handler.MiscellaneousIcons");
            final Field instanceField = iconsClass.getDeclaredField("INSTANCE");
            final Field markerField = iconsClass.getDeclaredField("corporeaIconStar");
            instanceField.setAccessible(true);
            markerField.setAccessible(true);
            final Object marker = markerField.get(instanceField.get(null));
            if (marker instanceof TextureAtlasSprite) {
                arcaneCore$networkMarker = (TextureAtlasSprite) marker;
            }
        } catch (ReflectiveOperationException | SecurityException ignored) {
            // The marker is cosmetic only.
        }
        return arcaneCore$networkMarker;
    }
}
