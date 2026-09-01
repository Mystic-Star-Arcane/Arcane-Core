package com.arcanecore.mixin;

import net.celestiald.cavebiomes.api.WorldHeightAPI;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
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
@Mixin(targets = "net.celestiald.cavebiomes.api.WorldHeightAPI", remap = false)
public abstract class CaveBiomesSimpleVoidHeightMixin {
    private static final String SIMPLE_VOID_PROVIDER =
            "me.modmuss50.svw.world.VoidWorldProvider";

    @Inject(method = "usesExtendedHeight(Lnet/minecraft/world/World;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void arcaneCore$enableSimpleVoidHeight(
            World world, CallbackInfoReturnable<Boolean> cir) {
        if (world != null && world.provider != null
                && arcaneCore$isSimpleVoidProvider(world.provider.getClass())) {
            cir.setReturnValue(Boolean.TRUE);
        }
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
