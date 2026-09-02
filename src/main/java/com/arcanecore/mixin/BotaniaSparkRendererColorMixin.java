package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaSparkColorAccess;
import com.arcanecore.botania.BotaniaSparkColorSupport;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

/** Tints ordinary mana sparks with their selected network color. */
@Pseudo
@Mixin(targets = "vazkii.botania.client.render.entity.RenderSparkBase", remap = false)
public abstract class BotaniaSparkRendererColorMixin {
    @Unique
    private static volatile TextureAtlasSprite arcaneCore$networkMarker;

    @Inject(
            method = "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lvazkii/botania/client/render/entity/RenderSparkBase;renderIcon(Lnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
                    ordinal = 0,
                    shift = At.Shift.AFTER,
                    remap = false
            ),
            remap = false,
            require = 0
    )
    private void arcaneCore$renderNetworkMarker(Entity entity, double x, double y, double z,
                                                 float yaw, float partialTicks, CallbackInfo ci) {
        if (!(entity instanceof BotaniaSparkColorAccess)) {
            return;
        }

        final TextureAtlasSprite marker = arcaneCore$getNetworkMarker();
        if (marker == null) {
            return;
        }

        final int color = BotaniaSparkColorSupport.getNetworkColor(
                ((BotaniaSparkColorAccess) entity).arcaneCore$getNetwork());
        final float alphaBase = 0.1F + (entity.isInvisible() ? 0F : 0.8F);
        final double time = entity.ticksExisted + partialTicks
                + new Random(entity.getEntityId()).nextInt(200);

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
                alphaBase);
        arcaneCore$invokeRenderIcon(Tessellator.getInstance(), marker);
        GlStateManager.color(1F, 1F, 1F, arcaneCore$getBaseAlpha(entity, partialTicks));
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
            final Object icons = instanceField.get(null);
            final Object marker = markerField.get(icons);
            if (marker instanceof TextureAtlasSprite) {
                arcaneCore$networkMarker = (TextureAtlasSprite) marker;
            }
        } catch (ReflectiveOperationException | SecurityException ignored) {
            // The marker is cosmetic; transfer logic must remain usable if
            // another Botania build changes its client icon container.
        }
        return arcaneCore$networkMarker;
    }

    @Unique
    private void arcaneCore$invokeRenderIcon(Tessellator tessellator, TextureAtlasSprite icon) {
        try {
            Method method = arcaneCore$findRenderIconMethod(getClass());
            if (method != null) {
                method.invoke(this, tessellator, icon);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Cosmetic marker only.
        }
    }

    @Unique
    private static Method arcaneCore$findRenderIconMethod(Class<?> type) {
        Class<?> current = type;
        while (current != null) {
            try {
                final Method method = current.getDeclaredMethod(
                        "renderIcon", Tessellator.class, TextureAtlasSprite.class);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    @Unique
    private static float arcaneCore$getBaseAlpha(Entity entity, float partialTicks) {
        final double time = entity.ticksExisted + partialTicks
                + new Random(entity.getEntityId()).nextInt(200);
        final float alphaBase = 0.1F + (entity.isInvisible() ? 0F : 0.8F);
        return (0.7F + 0.3F * (float) (Math.sin(time / 5.0) + 0.5) * 2F) * alphaBase;
    }
}
