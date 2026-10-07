package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPClientCompat;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.model.ModelLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/** Installs the Ultimate block-state mapper before Forge loads block models. */
@Mixin(ModelLoader.class)
public abstract class ArcaneCoreModelLoaderMixin {
    @Inject(method = "func_188640_b", at = @At("HEAD"), require = 0, remap = false)
    private void arcaneCore$registerUltimateStateMapper(CallbackInfo callbackInfo) {
        BlockModelShapes shapes = findBlockModelShapes((Object) this);
        if (shapes == null) {
            try {
                if (Minecraft.getMinecraft().getBlockRendererDispatcher() != null) {
                    shapes = Minecraft.getMinecraft().getBlockRendererDispatcher()
                            .getBlockModelShapes();
                }
            } catch (Throwable ignored) {
                // The renderer may not be exposed during an early resource reload.
            }
        }
        EnerGizeXPClientCompat.registerUltimateBlockStateMapper(shapes);
    }

    private static BlockModelShapes findBlockModelShapes(Object loader) {
        Class<?> type = loader.getClass();
        while (type != null) {
            for (Field field : type.getDeclaredFields()) {
                if (!BlockModelShapes.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    return (BlockModelShapes) field.get(loader);
                } catch (Throwable ignored) {
                    return null;
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }
}
