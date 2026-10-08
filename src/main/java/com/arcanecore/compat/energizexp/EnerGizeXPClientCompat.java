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

        ModelResourceLocation inventoryLocation = new ModelResourceLocation(id, "inventory");
        IBakedModel inventoryModel = models.getObject(inventoryLocation);
        IModel source = loadUltimateBlockModel(id);

        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelResourceLocation location =
                    new ModelResourceLocation(id, variantForState(state));
            IBakedModel replacement = null;
            try {
                ModelRotation rotation = rotationForState(state);
                if (source != null && rotation != null) {
                    replacement = source.bake(
                            rotation,
                            DefaultVertexFormats.BLOCK,
                            ModelLoader.defaultTextureGetter());
                }
            } catch (Throwable ignored) {
                // Some parallel model loaders reject a second bake during
                // ModelBakeEvent.  Use the already baked inventory model
                // below instead of exposing Forge's purple missing model.
            }

            if (!isUsableModel(replacement, missingModel)) {
                replacement = inventoryModel;
            }
            if (isUsableModel(replacement, missingModel)) {
                models.putObject(location, replacement);
            }
        }
    }

    private static IModel loadUltimateBlockModel(ResourceLocation id) {
        IModel model = loadModel(new ResourceLocation(
                id.getResourceDomain(), "block/" + id.getResourcePath()));
        if (model != null) {
            return model;
        }

        // The actual geometry is supplied by EnerGizeXP.  Loading it
        // directly also survives resource-loader implementations that do not
        // resolve the Arcane Core wrapper model during a parallel bake.
        model = loadModel(new ResourceLocation("energizexp",
                "block/" + id.getResourcePath()));
        if (model != null) {
            return model;
        }

        return loadModel(new ResourceLocation(
                id.getResourceDomain(), "item/" + id.getResourcePath()));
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
                return new ModelResourceLocation(id, variantForState(state));
            }
        };
    }
}
