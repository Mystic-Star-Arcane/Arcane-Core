package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps Caves-Not-Cliffs' own ore feature able to replace its deep stone.
 * The target is Caves' TargetRule, not a Farmers-Future-Delight compatibility
 * class and not a generic block-name heuristic.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.V118OreFeature$TargetRule",
        remap = false, priority = 1500)
public abstract class CavesNotCliffsDeepOreTargetMixin {
    @Inject(
            method = "matches",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$allowDeepMaterial(@Coerce Object material,
            CallbackInfoReturnable<Boolean> cir) {
        if (arcaneCore$isDeepRule(this)
                && arcaneCore$isDeepMaterial(material)) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }

    private static boolean arcaneCore$isDeepRule(Object rule) {
        if (!(rule instanceof Enum)) {
            return false;
        }
        String name = ((Enum<?>) rule).name()
                .toUpperCase(java.util.Locale.ROOT);
        return name.contains("DEEPSLATE") || name.contains("DEEP_STONE")
                || name.contains("DEEPSTONE");
    }

    private static boolean arcaneCore$isDeepMaterial(Object material) {
        if (material == null) {
            return false;
        }
        String name = material instanceof Enum
                ? ((Enum<?>) material).name()
                : String.valueOf(material);
        name = name.toUpperCase(java.util.Locale.ROOT);
        return name.contains("DEEPSLATE") || name.contains("DEEP_STONE")
                || name.contains("DEEPSTONE") || name.contains("DARK_STONE")
                || name.contains("DARKSTONE");
    }
}
