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

import javax.vecmath.Matrix4f;

/** Client-only model registration for the Ultimate converter. */
public final class EnerGizeXPClientCompat {
    private static final ResourceLocation ULTIMATE_MODEL_ID =
            new ResourceLocation("energizexp", "xpconv_ultimate");
    private static volatile IBakedModel unrotatedModelCache;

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
        unrotatedModelCache = null;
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

        IBakedModel inventoryModel = getUnrotatedInventoryModel(
                models,
                missingModel);
        if (!isUsableModel(inventoryModel, missingModel)) {
            return;
        }

        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelResourceLocation location = modelLocationForState(state);
            IBakedModel replacement = rotateInventoryModel(inventoryModel, state);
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
     * Resolves the placed-block model without ever loading the rotated
     * blockstate variant as geometry.  This is also used by the BlockModelShapes
     * fallback, because a stale directional entry can otherwise win over the
     * corrected center-rotation path.
     */
    public static IBakedModel resolveUltimateModel(
            IBlockState state,
            IBakedModel inventoryModel,
            IBakedModel missingModel) {
        IBakedModel base = inventoryModel;
        if (!isUsableModel(base, missingModel)) {
            base = bakeUnrotatedInventoryModel(missingModel);
        }
        if (!isUsableModel(base, missingModel)) {
            return null;
        }
        return rotateInventoryModel(base, state);
    }

    /**
     * Returns the model key used by the block-state mapper.  The block is
     * registered by Arcane Core, but its actual four-way model is supplied by
     * EnerGizeXP, so the model namespace must remain energizexp.
     */
    public static ModelResourceLocation modelLocationForState(IBlockState state) {
        return new ModelResourceLocation(ULTIMATE_MODEL_ID, variantForState(state));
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
                EnerGizeXPConvertorCompat.ULTIMATE_ID.split(":")[0],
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
                EnerGizeXPConvertorCompat.ULTIMATE_ID.split(":")[0],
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
        if (rotation == ModelRotation.X0_Y0) {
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
            // The inventory fallback is already baked in block-corner
            // coordinates (0..1).  Build the placement transform explicitly
            // around (0.5, 0.5, 0.5).  Calling the deprecated
            // TRSRTransformation(ModelRotation) constructor is not safe here:
            // in Forge 1.12.2 ModelRotation#getMatrix() is itself supplied by
            // Forge and may already contain the centre conversion.  Applying
            // blockCenterToCorner on that result is then a second conversion
            // and causes the exact one-block east/south/west displacement
            // reported for this machine.
            this.transform = centeredHorizontalRotation(rotation);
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

    private static TRSRTransformation centeredHorizontalRotation(ModelRotation rotation) {
        float angle;
        switch (rotation) {
            case X0_Y90:
                angle = (float) -Math.PI / 2.0F;
                break;
            case X0_Y180:
                angle = (float) -Math.PI;
                break;
            case X0_Y270:
                angle = (float) -(Math.PI * 1.5F);
                break;
            case X0_Y0:
            default:
                return TRSRTransformation.identity();
        }

        Matrix4f matrix = new Matrix4f();
        matrix.setIdentity();
        matrix.rotY(angle);

        // Convert the rotation around the origin into a rotation around the
        // centre of one block without relying on Forge's overloaded rotation
        // helpers, whose input coordinate convention differs by call site.
        javax.vecmath.Vector4f centre = new javax.vecmath.Vector4f(0.5F, 0.5F, 0.5F, 1.0F);
        matrix.transform(centre);
        matrix.m03 += 0.5F - centre.x;
        matrix.m13 += 0.5F - centre.y;
        matrix.m23 += 0.5F - centre.z;
        return new TRSRTransformation(matrix);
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
