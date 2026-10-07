package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Applies a deterministic 50% alpha texture to the two requested sprites. */
@Mixin(value = TextureAtlasSprite.class, remap = false, priority = 1800)
public abstract class TransparentMachineTextureMixin {
    private static final int MAX_ALPHA = 128;

    @Shadow
    protected List<int[][]> framesTextureData;

    @Inject(
            method = "loadSpriteFrames(Lnet/minecraft/client/resources/IResource;I)V",
            at = @At("TAIL"),
            require = 1,
            remap = false
    )
    private void arcaneCore$applyTransparentTexture(
            IResource resource, int mipmapLevels, CallbackInfo callbackInfo) {
        TextureAtlasSprite sprite = (TextureAtlasSprite) (Object) this;
        if (!TransparentMachineBlockCompat.isTargetTexture(sprite.getIconName())
                || framesTextureData == null) {
            return;
        }

        for (int[][] frame : framesTextureData) {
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
