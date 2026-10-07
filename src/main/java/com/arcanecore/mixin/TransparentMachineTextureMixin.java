package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Applies a deterministic 50% alpha texture to the two requested sprites. */
@Pseudo
@Mixin(targets = "net.minecraft.client.renderer.texture.TextureAtlasSprite",
        remap = false, priority = 1800)
public abstract class TransparentMachineTextureMixin {
    private static final int MAX_ALPHA = 128;

    @Invoker(value = "func_94215_i", remap = false)
    protected abstract String arcaneCore$getIconName();

    @Invoker(value = "func_110967_i", remap = false)
    protected abstract int arcaneCore$getFrameCount();

    @Invoker(value = "func_147965_a", remap = false)
    protected abstract int[][] arcaneCore$getFrameTextureData(int index);

    @Inject(
            method = "func_188539_a(Lnet/minecraft/client/resources/IResource;I)V",
            at = @At("TAIL"),
            require = 0,
            remap = false
    )
    private void arcaneCore$applyTransparentTexture(
            IResource resource, int mipmapLevels, CallbackInfo callbackInfo) {
        if (!TransparentMachineBlockCompat.isTargetTexture(arcaneCore$getIconName())) {
            return;
        }

        for (int frameIndex = 0; frameIndex < arcaneCore$getFrameCount(); ++frameIndex) {
            int[][] frame = arcaneCore$getFrameTextureData(frameIndex);
            if (frame == null) {
                continue;
            }
            for (int[] pixels : frame) {
                if (pixels == null) {
                    continue;
                }
                for (int index = 0; index < pixels.length; ++index) {
                    int color = pixels[index];
                    int alpha = (color >>> 24) & 0xFF;
                    if (alpha > MAX_ALPHA) {
                        pixels[index] = (color & 0x00FFFFFF) | (MAX_ALPHA << 24);
                    }
                }
            }
        }
    }
}
