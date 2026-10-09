package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import com.arcanecore.compat.energizexp.EnerGizeXPClientCompat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.ModelManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Resolves the Ultimate converter from one unrotated model and applies the
 * placement rotation around the block center.
 */
@Mixin(value = BlockModelShapes.class, remap = false)
public abstract class ArcaneCoreUltimateBlockModelMixin {
    @Inject(
            method = "func_178125_b",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$resolveUltimateModel(
            IBlockState state, CallbackInfoReturnable<IBakedModel> callbackInfo) {
        if (state == null
                || !EnerGizeXPConvertorCompat.isUltimateBlock(state.getBlock())) {
            return;
        }

        ModelManager manager = ((BlockModelShapes) (Object) this).getModelManager();
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        IBakedModel inventoryModel = manager.getModel(new ModelResourceLocation(id, "inventory"));
        IBakedModel model = EnerGizeXPClientCompat.resolveUltimateModel(
                state,
                inventoryModel,
                manager.getMissingModel());
        if (model != null && model != manager.getMissingModel()) {
            callbackInfo.setReturnValue(model);
            return;
        }

        // Preserve a successfully baked directional entry as the final
        // compatibility fallback if the source model is unavailable during a
        // resource reload.  This branch is never used when the normal model
        // or our direct source bake is available.
        model = manager.getModel(EnerGizeXPClientCompat.modelLocationForState(state));
        if (model != null && model != manager.getMissingModel()) {
            callbackInfo.setReturnValue(model);
        }
    }
}
