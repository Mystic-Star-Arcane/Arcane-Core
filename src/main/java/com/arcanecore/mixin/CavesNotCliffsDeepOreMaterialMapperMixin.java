package com.arcanecore.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

/**
 * Keeps Caves-Not-Cliffs' native ore pipeline aware of its deep-layer base
 * block. The fix is placed at Caves' own material mapper boundary, so the
 * normal V118 ore catalog is retained for both built-in and add-on ores.
 * Farmers-Future-Delight is not a runtime dependency.
 */
@Pseudo
@Mixin(
        targets = "net.celestiald.cavesnotcliffs.world.V118OreBlockMapper",
        remap = false,
        priority = 1800
)
public abstract class CavesNotCliffsDeepOreMaterialMapperMixin {
    @Unique
    private static volatile Object arcaneCore$deepslateMaterial;

    @Inject(
            method = "materialFor",
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$mapDeepLayer(IBlockState state,
            CallbackInfoReturnable<Object> cir) {
        if (!arcaneCore$isDeepBaseBlock(state)) {
            return;
        }

        Object deepslate = arcaneCore$deepslateMaterial(cir.getReturnValue());
        if (deepslate != null && cir.getReturnValue() != deepslate) {
            cir.setReturnValue(deepslate);
        }
    }

    @Unique
    private static boolean arcaneCore$isDeepBaseBlock(IBlockState state) {
        if (state == null || state.getBlock() == null) {
            return false;
        }
        ResourceLocation id = state.getBlock().getRegistryName();
        if (id == null) {
            return false;
        }

        String path = id.getResourcePath();
        if (path == null) {
            return false;
        }
        path = path.toLowerCase(Locale.ROOT);
        return "deepslate".equals(path)
                || "deepstone".equals(path)
                || "deep_stone".equals(path);
    }

    @Unique
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object arcaneCore$deepslateMaterial(Object current) {
        if (current == null || !current.getClass().isEnum()) {
            return null;
        }

        Object cached = arcaneCore$deepslateMaterial;
        if (cached != null && cached.getClass() == current.getClass()) {
            return cached;
        }

        synchronized (CavesNotCliffsDeepOreMaterialMapperMixin.class) {
            cached = arcaneCore$deepslateMaterial;
            if (cached != null && cached.getClass() == current.getClass()) {
                return cached;
            }
            try {
                Object value = Enum.valueOf((Class<? extends Enum>) current.getClass(),
                        "DEEPSLATE");
                arcaneCore$deepslateMaterial = value;
                return value;
            } catch (IllegalArgumentException ignored) {
                arcaneCore$deepslateMaterial = null;
                return null;
            }
        }
    }
}
