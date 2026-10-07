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
 * Provides a final block-rendering fallback for the Arcane Core Ultimate
 * converter.  Some parallel/third-party model loaders can leave the block
 * state cache pointing at the missing model even though the item model was
 * baked successfully.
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
        IBakedModel model = manager.getModel(new ModelResourceLocation(
                id, EnerGizeXPClientCompat.variantForState(state)));
        if (model == null || model == manager.getMissingModel()) {
            model = manager.getModel(new ModelResourceLocation(id, "inventory"));
        }
        if (model != null && model != manager.getMissingModel()) {
            callbackInfo.setReturnValue(model);
        }
    }
}
