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
import net.minecraftforge.common.model.TRSRTransformation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    private static final ResourceLocation ULTIMATE_REGISTERED_ID =
            new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
    private static final ResourceLocation ULTIMATE_MODEL_ID =
            new ResourceLocation("energizexp", "xpconv_ultimate");
    private static final ResourceLocation ULTIMATE_DIRECTIONAL_MODEL_ID =
            new ResourceLocation("arcane_core", "xpconv_ultimate_directional");
    private static volatile IBakedModel unrotatedModelCache;
    private static final Map<ModelRotation, IBakedModel> directionalModelCache =
            Collections.synchronizedMap(new EnumMap<ModelRotation, IBakedModel>(ModelRotation.class));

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
            // Keep one independent key per block state.  The final baked
            // models are supplied by repairUltimateBakedModels below; they
            // must not be reloaded through a y-rotated blockstate variant.
            ModelLoader.setCustomStateMapper(block, new StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                    return modelLocationForState(state);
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
        unrotatedModelCache = null;
        directionalModelCache.clear();
        registerUltimateBlockStateMapper(event.getModelManager().getBlockModelShapes());
        bakeUltimateDirectionalModels(event.getModelRegistry(), event.getModelManager().getMissingModel());
    }

    /**
     * Some model-cache implementations retain the inventory entry but omit
     * the block-state entries for blocks registered by a compatibility layer.
     * Bake four final block models here so the placed block never depends on
     * the rotated blockstate cache or an inventory-model fallback.
     */
    private static void bakeUltimateDirectionalModels(
            IRegistry<ModelResourceLocation, IBakedModel> models,
            IBakedModel missingModel) {
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        Block block = Block.REGISTRY.getObject(id);
        if (block == null) {
            return;
        }

        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelResourceLocation location = modelLocationForState(state);
            IBakedModel replacement = bakeDirectionalModel(state, missingModel);
            if (!isUsableModel(replacement, missingModel)
                    && rotationForState(state) == ModelRotation.X0_Y0) {
                replacement = getUnrotatedInventoryModel(models, missingModel);
            }
            if (isUsableModel(replacement, missingModel)) {
                models.putObject(location, replacement);
            }
        }
    }

    private static IBakedModel getUnrotatedInventoryModel(
            IRegistry<ModelResourceLocation, IBakedModel> models,
            IBakedModel missingModel) {
        ResourceLocation id = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        IBakedModel inventoryModel = models.getObject(
                new ModelResourceLocation(id, "inventory"));
        if (isUsableModel(inventoryModel, missingModel)) {
            return inventoryModel;
        }
        return bakeUnrotatedInventoryModel(missingModel);
    }

    /**
     * Resolves the placed-block model without using the blockstate variant
     * loader.  The directional result is baked directly from the source model
     * with Forge's own centered ModelRotation transform.
     */
    public static IBakedModel resolveUltimateModel(
            IBlockState state,
            IBakedModel inventoryModel,
            IBakedModel missingModel) {
        IBakedModel directional = bakeDirectionalModel(state, missingModel);
        if (isUsableModel(directional, missingModel)) {
            return directional;
        }
        if (rotationForState(state) == ModelRotation.X0_Y0
                && isUsableModel(inventoryModel, missingModel)) {
            return inventoryModel;
        }
        return null;
    }

    /**
     * Bakes a final directional model directly from the unrotated source.
     * Calling IModel.bake with Forge's ModelRotation avoids both the parallel
     * blockstate cache and any second runtime vertex transformation.
     */
    private static IBakedModel bakeDirectionalModel(
            IBlockState state,
            IBakedModel missingModel) {
        ModelRotation rotation = rotationForState(state);
        if (rotation == null) {
            return null;
        }

        IBakedModel cached = directionalModelCache.get(rotation);
        if (isUsableModel(cached, missingModel)) {
            return cached;
        }

        try {
            IModel source = loadUltimateBlockModel();
            if (source == null) {
                return null;
            }
            IBakedModel baked = source.bake(
                    TRSRTransformation.from(rotation),
                    DefaultVertexFormats.BLOCK,
                    ModelLoader.defaultTextureGetter());
            if (isUsableModel(baked, missingModel)) {
                directionalModelCache.put(rotation, baked);
                return baked;
            }
        } catch (Throwable ignored) {
            // Keep the normal missing-model behavior if an optional model is
            // unavailable during a resource reload.
        }
        return null;
    }

    /** Returns the model key used by the block-state mapper. */
    public static ModelResourceLocation modelLocationForState(IBlockState state) {
        return new ModelResourceLocation(
                ULTIMATE_DIRECTIONAL_MODEL_ID,
                variantForState(state));
    }

    private static IBakedModel bakeUnrotatedInventoryModel(IBakedModel missingModel) {
        IBakedModel cached = unrotatedModelCache;
        if (isUsableModel(cached, missingModel)) {
            return cached;
        }

        try {
            IModel source = loadUltimateBlockModel();
            if (source == null) {
                return null;
            }
            IBakedModel baked = source.bake(
                    source.getDefaultState(),
                    DefaultVertexFormats.BLOCK,
                    ModelLoader.defaultTextureGetter());
            if (isUsableModel(baked, missingModel)) {
                unrotatedModelCache = baked;
                return baked;
            }
        } catch (Throwable ignored) {
            // Keep the normal missing-model behavior if an optional model is
            // unavailable during a resource reload.
        }
        return null;
    }

    private static IModel loadUltimateBlockModel() {
        IModel model = loadModel(new ResourceLocation(
                ULTIMATE_REGISTERED_ID.getResourceDomain(),
                "block/xpconv_ultimate"));
        if (model != null) {
            return model;
        }

        model = loadModel(new ResourceLocation(
                ULTIMATE_MODEL_ID.getResourceDomain(),
                "block/" + ULTIMATE_MODEL_ID.getResourcePath()));
        if (model != null) {
            return model;
        }

        model = loadModel(new ResourceLocation(
                ULTIMATE_REGISTERED_ID.getResourceDomain(),
                "item/xpconv_ultimate"));
        if (model != null) {
            return model;
        }

        return loadModel(new ResourceLocation(
                "energizexp", "item/xpconv_ultimate"));
    }

    private static IModel loadModel(ResourceLocation location) {
        try {
            IModel model = ModelLoaderRegistry.getModel(location);
            return model == ModelLoaderRegistry.getMissingModel() ? null : model;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isUsableModel(IBakedModel model, IBakedModel missingModel) {
        return model != null
                && model != missingModel
                && model != ModelLoaderRegistry.getMissingModel();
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
                return modelLocationForState(state);
            }
        };
    }
}
