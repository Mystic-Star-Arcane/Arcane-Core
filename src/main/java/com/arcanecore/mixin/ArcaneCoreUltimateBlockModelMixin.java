package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPClientCompat;
import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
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

/** Ensures the Arcane Core Ultimate block cannot fall through to the missing model. */
@Mixin(value = BlockModelShapes.class, remap = false)
public abstract class ArcaneCoreUltimateBlockModelMixin {
    @Inject(
            method = "getModelForState(Lnet/minecraft/block/state/IBlockState;)"
                    + "Lnet/minecraft/client/renderer/block/model/IBakedModel;",
            at = @At("HEAD"),
            cancellable = true,
            require = 1
    )
    private void arcaneCore$resolveUltimateModel(
            IBlockState state, CallbackInfoReturnable<IBakedModel> callbackInfo) {
        if (state == null || !EnerGizeXPConvertorCompat.isUltimateBlock(state.getBlock())) {
            return;
        }

        ModelManager manager = ((BlockModelShapes) (Object) this).getModelManager();
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        IBakedModel model = manager.getModel(
                new ModelResourceLocation(id, EnerGizeXPClientCompat.variantForState(state)));
        if (model == null || model == manager.getMissingModel()) {
            model = manager.getModel(new ModelResourceLocation(id, "inventory"));
        }
        if (model != null && model != manager.getMissingModel()) {
            callbackInfo.setReturnValue(model);
        }
    }
}
