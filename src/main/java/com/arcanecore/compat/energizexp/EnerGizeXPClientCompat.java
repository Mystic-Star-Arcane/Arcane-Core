package com.arcanecore.compat.energizexp;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.IRegistry;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.ModelLoader;

import java.util.Map;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    private EnerGizeXPClientCompat() {
    }

    public static void registerUltimateModel() {
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        // Model registration must use the object that Forge actually put in
        // the registry.  The compatibility getter can create a detached
        // fallback object when the optional mod's registry event has not
        // completed yet; mapping that object leaves the placed block unmapped.
        Block block = Block.REGISTRY.getObject(id);
        if (block != null) {
            // Keep the block-state variant in the model key so Forge applies
            // the rotations declared by assets/arcane_core/blockstates.
            ModelLoader.setCustomStateMapper(block, new StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                    return new ModelResourceLocation(id, variantForState(state));
                }
            });
        }

        Item item = Item.REGISTRY.getObject(id);
        if (item != null) {
            ModelLoader.setCustomModelResourceLocation(
                    item,
                    0,
                    new ModelResourceLocation(
                            id,
                            "inventory"));
        }
    }

    /** Ensures the mapper is installed before ModelLoader enumerates blocks. */
    public static void registerUltimateBlockStateMapper(BlockModelShapes shapes) {
        if (shapes == null) {
            return;
        }
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        Block block = Block.REGISTRY.getObject(id);
        if (block != null) {
            shapes.registerBlockWithStateMapper(block, ultimateStateMapper(id));
        }
    }

    /**
     * Repairs the state entries after all model loaders and disk caches have
     * populated the baked registry.  The item model is already known to work,
     * so it is a reliable fallback for a newly registered block whose state
     * entries were omitted by a third-party model cache.
     */
    public static void repairUltimateBakedModels(ModelBakeEvent event) {
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        Block block = Block.REGISTRY.getObject(id);
        if (block == null) {
            return;
        }

        // ModelBakeEvent is fired immediately before Forge rebuilds
        // BlockModelShapes.  Register the same state-aware mapper here too,
        // so resource reloads retain the four directional variants.
        registerUltimateBlockStateMapper(event.getModelManager().getBlockModelShapes());

        IRegistry<ModelResourceLocation, IBakedModel> models = event.getModelRegistry();
        ModelResourceLocation itemLocation = new ModelResourceLocation(id, "inventory");
        IBakedModel itemModel = models.getObject(itemLocation);
        if (itemModel == null || itemModel == event.getModelManager().getMissingModel()) {
            return;
        }

        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelResourceLocation stateLocation =
                    new ModelResourceLocation(id, variantForState(state));
            IBakedModel stateModel = models.getObject(stateLocation);
            if (stateModel == null || stateModel == event.getModelManager().getMissingModel()) {
                models.putObject(stateLocation, itemModel);
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static String variantForState(IBlockState state) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<IProperty<?>, Comparable<?>> entry : state.getProperties().entrySet()) {
            if (result.length() > 0) {
                result.append(',');
            }
            result.append(entry.getKey().getName());
            result.append('=');
            IProperty property = entry.getKey();
            result.append(property.getName(entry.getValue()));
        }
        return result.length() == 0 ? "normal" : result.toString();
    }

    private static StateMapperBase ultimateStateMapper(final ResourceLocation id) {
        return new StateMapperBase() {
            @Override
            protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                return new ModelResourceLocation(id, variantForState(state));
            }
        };
    }
}
