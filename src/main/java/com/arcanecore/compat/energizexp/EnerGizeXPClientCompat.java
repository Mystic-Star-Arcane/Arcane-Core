package com.arcanecore.compat.energizexp;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelRotation;
import net.minecraft.client.renderer.block.model.BakedQuad;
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
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.client.model.pipeline.IVertexConsumer;
import net.minecraftforge.client.model.pipeline.TRSRTransformer;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.common.model.TRSRTransformation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    /**
     * The block and item are registered by Arcane Core.  Keep this namespace
     * for every block-state key; using the optional mod's namespace here
     * leaves BlockModelShapes with a key which does not belong to the actual
     * registered block and produces the purple missing model.
     */
    private static final ResourceLocation ULTIMATE_MODEL_ID =
            new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);

    private static final ResourceLocation ENERGIZEXP_GEOMETRY_ID =
            new ResourceLocation("energizexp", "xpconv_ultimate");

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
            // the rotations declared by EnerGizeXP's blockstate file.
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

        ModelResourceLocation inventoryLocation = new ModelResourceLocation(id, "inventory");
        IBakedModel inventoryModel = models.getObject(inventoryLocation);

        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelResourceLocation location = modelLocationForState(state);
            IBakedModel replacement = bakeDirectionalModel(state);

            if (!isUsableModel(replacement, missingModel)) {
                replacement = rotateInventoryModel(inventoryModel, state);
            }
            if (isUsableModel(replacement, missingModel)) {
                models.putObject(location, replacement);
            }
        }
    }

    /**
     * Returns the model key used by the block-state mapper.  The model key
     * must use the namespace of the registered Arcane Core block so it is the
     * same key that BlockModelShapes stores for the placed block state.
     */
    public static ModelResourceLocation modelLocationForState(IBlockState state) {
        return new ModelResourceLocation(ULTIMATE_MODEL_ID, variantForState(state));
    }

    private static IBakedModel bakeDirectionalModel(IBlockState state) {
        try {
            // Loading the variant through the blockstate loader preserves the
            // y rotation from arcane_core:blockstates/xpconv_ultimate.json.
            IModel variant = ModelLoaderRegistry.getModel(modelLocationForState(state));
            if (variant != ModelLoaderRegistry.getMissingModel()) {
                IBakedModel baked = variant.bake(
                        variant.getDefaultState(),
                        DefaultVertexFormats.BLOCK,
                        ModelLoader.defaultTextureGetter());
                if (baked != null) {
                    return baked;
                }
            }
        } catch (Throwable ignored) {
            // Fall through to the direct model bake below.
        }

        try {
            IModel source = loadUltimateBlockModel();
            ModelRotation rotation = rotationForState(state);
            if (source != null && rotation != null) {
                return source.bake(
                        rotation,
                        DefaultVertexFormats.BLOCK,
                        ModelLoader.defaultTextureGetter());
            }
        } catch (Throwable ignored) {
            // The rotated inventory model below is the final safe fallback.
        }
        return null;
    }

    private static IModel loadUltimateBlockModel() {
        IModel model = loadModel(new ResourceLocation(
                ULTIMATE_MODEL_ID.getResourceDomain(),
                "block/" + ULTIMATE_MODEL_ID.getResourcePath()));
        if (model != null) {
            return model;
        }

        // The actual geometry is supplied by EnerGizeXP.  Loading it
        // directly also survives resource-loader implementations that do not
        // resolve the Arcane Core wrapper model during a parallel bake.
        model = loadModel(new ResourceLocation(
                ENERGIZEXP_GEOMETRY_ID.getResourceDomain(),
                "block/" + ENERGIZEXP_GEOMETRY_ID.getResourcePath()));
        if (model != null) {
            return model;
        }

        return loadModel(new ResourceLocation(
                ULTIMATE_MODEL_ID.getResourceDomain(),
                "item/" + ULTIMATE_MODEL_ID.getResourcePath()));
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

    /**
     * The inventory model has the correct geometry but no block-state
     * rotation.  Rotate its baked quads when it is used as a last-resort
     * block model, instead of mapping all four states to the same geometry.
     */
    public static IBakedModel rotateInventoryModel(IBakedModel inventoryModel,
                                                    IBlockState state) {
        ModelRotation rotation = rotationForState(state);
        if (inventoryModel == null || rotation == null) {
            return inventoryModel;
        }
        return new RotatedBakedModel(inventoryModel, rotation);
    }

    private static final class RotatedBakedModel
            extends BakedModelWrapper<IBakedModel> {
        private final TRSRTransformation transform;
        private final TRSRTransformation inverse;

        private RotatedBakedModel(IBakedModel originalModel, ModelRotation rotation) {
            super(originalModel);
            // Baked quad positions use the block-corner coordinate system
            // (0..1), while ModelRotation is defined around the block center.
            // Convert the transform before applying it; otherwise east,
            // south and west rotate around (0, 0, 0) and move by whole blocks.
            this.transform = TRSRTransformation.blockCenterToCorner(
                    TRSRTransformation.from(rotation));
            this.inverse = transform.inverse();
        }

        @Override
        public List<BakedQuad> getQuads(
                IBlockState state, EnumFacing side, long rand) {
            EnumFacing sourceSide = side == null ? null : inverse.rotate(side);
            List<BakedQuad> source = originalModel.getQuads(state, sourceSide, rand);
            if (source == null || source.isEmpty()) {
                return Collections.emptyList();
            }

            List<BakedQuad> result = new ArrayList<BakedQuad>(source.size());
            for (BakedQuad quad : source) {
                result.add(rotateQuad(quad));
            }
            return result;
        }

        private BakedQuad rotateQuad(BakedQuad quad) {
            UnpackedBakedQuad.Builder builder =
                    new UnpackedBakedQuad.Builder(DefaultVertexFormats.BLOCK);
            IVertexConsumer consumer = new TRSRTransformer(
                    new RotatedOrientationConsumer(builder, transform), transform);
            quad.pipe(consumer);
            return builder.build();
        }
    }

    private static final class RotatedOrientationConsumer implements IVertexConsumer {
        private final IVertexConsumer delegate;
        private final TRSRTransformation transform;

        private RotatedOrientationConsumer(
                IVertexConsumer delegate, TRSRTransformation transform) {
            this.delegate = delegate;
            this.transform = transform;
        }

        @Override
        public net.minecraft.client.renderer.vertex.VertexFormat getVertexFormat() {
            return delegate.getVertexFormat();
        }

        @Override
        public void setQuadTint(int tint) {
            delegate.setQuadTint(tint);
        }

        @Override
        public void setQuadOrientation(EnumFacing orientation) {
            delegate.setQuadOrientation(
                    orientation == null ? null : transform.rotate(orientation));
        }

        @Override
        public void setApplyDiffuseLighting(boolean diffuse) {
            delegate.setApplyDiffuseLighting(diffuse);
        }

        @Override
        public void setTexture(
                net.minecraft.client.renderer.texture.TextureAtlasSprite texture) {
            delegate.setTexture(texture);
        }

        @Override
        public void put(int element, float... data) {
            delegate.put(element, data);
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
                return modelLocationForState(state);
            }
        };
    }
}
