package com.arcanecore.mixin;

import com.arcanecore.compat.startup.RenderedModelIndex;
import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** Preserves FFD's model matching while replacing its per-variant block scan. */
@Pseudo
@Mixin(targets = "xy177.farmersfuturedelight.api.WaterloggedBlockApi", remap = false)
public abstract class FFDWaterloggedModelIndexMixin {
    @Shadow @Final private static Set<Block> RENDERED_BLOCKS;
    @Shadow @Final private static Set<ResourceLocation> RENDERED_MODELS;
    @Unique private static RenderedModelIndex arcaneCore$renderedBlockNames;

    @Inject(method = {"registerRenderedBlock", "unregisterRenderedBlock",
            "registerRenderedModel", "unregisterRenderedModel"}, at = @At("RETURN"), require = 1)
    private static void arcaneCore$invalidateBlockNames(CallbackInfo callback) {
        arcaneCore$renderedBlockNames = null;
    }

    @Inject(method = "isRenderedModel", at = @At("HEAD"), cancellable = true, require = 1)
    private static void arcaneCore$lookupRenderedModel(ResourceLocation model,
            CallbackInfoReturnable<Boolean> callback) {
        // The target and every registration method are static synchronized;
        // the same class monitor protects the original sets and this index.
        if (model == null) {
            callback.setReturnValue(false);
            return;
        }
        if (!RENDERED_MODELS.isEmpty() && RENDERED_MODELS.contains(
                new ResourceLocation(model.getResourceDomain(), model.getResourcePath()))) {
            callback.setReturnValue(true);
            return;
        }
        if (arcaneCore$renderedBlockNames == null) {
            RenderedModelIndex index = new RenderedModelIndex();
            for (Block block : RENDERED_BLOCKS) {
                ResourceLocation name = block.getRegistryName();
                if (name != null) {
                    index.add(name.getResourceDomain(), name.getResourcePath());
                }
            }
            arcaneCore$renderedBlockNames = index;
        }
        callback.setReturnValue(arcaneCore$renderedBlockNames.contains(model.getResourceDomain(), model.getResourcePath()));
    }
}
