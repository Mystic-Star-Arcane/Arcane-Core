package com.arcanecore.compat.energizexp;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelRotation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.IRegistry;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;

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
     * Re-registers the mapper during a resource reload.  Never replace a
     * missing block-state model with the inventory model: the inventory model
     * has no block-state rotation and makes every placed machine face the same
     * way, hiding the real model-loading problem.
     */
    public static void repairUltimateBakedModels(ModelBakeEvent event) {
        registerUltimateBlockStateMapper(event.getModelManager().getBlockModelShapes());
        bakeUltimateDirectionalModels(event.getModelRegistry(), event.getModelManager().getMissingModel());
    }

    /**
     * Some model-cache implementations retain the inventory entry but omit
     * the block-state entries for blocks registered by a compatibility layer.
     * Bake the real block model here so the placed block never depends on an
     * inventory-model fallback and retains the four rotations from the
     * blockstate file.
     */
    private static void bakeUltimateDirectionalModels(
            IRegistry<ModelResourceLocation, IBakedModel> models,
            IBakedModel missingModel) {
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        Block block = Block.REGISTRY.getObject(id);
        if (block == null) {
            return;
        }

        IModel source = loadUltimateBlockModel(id);
        if (source == null || source == ModelLoaderRegistry.getMissingModel()) {
            return;
        }

        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelRotation rotation = rotationForState(state);
            if (rotation == null) {
                continue;
            }

            try {
                IBakedModel baked = source.bake(
                        rotation,
                        DefaultVertexFormats.BLOCK,
                        ModelLoader.defaultTextureGetter());
                if (baked != null && baked != missingModel) {
                    models.putObject(
                            new ModelResourceLocation(id, variantForState(state)),
                            baked);
                }
            } catch (Throwable ignored) {
                // Leave Forge's normal model result in place if another
                // renderer supplies an incompatible model implementation.
            }
        }
    }

    private static IModel loadUltimateBlockModel(ResourceLocation id) {
        ResourceLocation blockModel = new ResourceLocation(
                id.getResourceDomain(), "block/" + id.getResourcePath());
        try {
            IModel model = ModelLoaderRegistry.getModel(blockModel);
            if (model != ModelLoaderRegistry.getMissingModel()) {
                return model;
            }
        } catch (Throwable ignored) {
        }

        try {
            IModel model = ModelLoaderRegistry.getModel(id);
            return model == ModelLoaderRegistry.getMissingModel() ? null : model;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings("rawtypes")
    private static ModelRotation rotationForState(IBlockState state) {
        for (IProperty property : state.getPropertyKeys()) {
            if (!"facing".equals(property.getName())
                    || property.getValueClass() != EnumFacing.class) {
                continue;
            }

            EnumFacing facing = (EnumFacing) state.getValue(property);
            switch (facing) {
                case SOUTH:
                    return ModelRotation.X0_Y180;
                case WEST:
                    return ModelRotation.X0_Y270;
                case EAST:
                    return ModelRotation.X0_Y90;
                case NORTH:
                default:
                    return ModelRotation.X0_Y0;
            }
        }
        return null;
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
