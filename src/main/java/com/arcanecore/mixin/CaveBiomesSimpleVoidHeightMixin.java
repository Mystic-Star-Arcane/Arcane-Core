package com.arcanecore.mixin;

import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends CaveBiomesAPI's height semantics to Simple-Void-World.
 *
 * <p>CaveBiomesAPI deliberately limits its default opt-in marker to the
 * Overworld. Simple-Void-World uses its own dimension provider, so it cannot
 * opt in through that marker. This compatibility mixin changes only the
 * API's world predicate for the Simple-Void-World provider; all height,
 * chunk, lighting, entity, and boundary behavior remains implemented by
 * CaveBiomesAPI itself.</p>
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavebiomes.api.WorldHeightAPI", remap = false)
public abstract class CaveBiomesSimpleVoidHeightMixin {
    @Unique
    private static final ClassValue<Boolean> SIMPLE_VOID_PROVIDER_CACHE = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(Class<?> providerType) {
            return arcaneCore$isSimpleVoidProvider(providerType);
        }
    };

    private static final String SIMPLE_VOID_PROVIDER =
            "me.modmuss50.svw.world.VoidWorldProvider";

    @Inject(method = "usesExtendedHeight", at = @At("HEAD"),
            cancellable = true, remap = false)
    private static void arcaneCore$enableSimpleVoidHeight(
            World world, CallbackInfoReturnable<Boolean> cir) {
        // This override belongs exclusively to Simple-Void's provider. Every
        // other dimension, including the Overworld, keeps CaveBiomesAPI's
        // original result.
        if (world == null || world.provider == null
                || !SIMPLE_VOID_PROVIDER_CACHE.get(world.provider.getClass())) {
            return;
        }
        cir.setReturnValue(Boolean.TRUE);
    }

    @Unique
    private static boolean arcaneCore$isSimpleVoidProvider(Class<?> providerType) {
        for (Class<?> type = providerType; type != null; type = type.getSuperclass()) {
            if (SIMPLE_VOID_PROVIDER.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }
}
