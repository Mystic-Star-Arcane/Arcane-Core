package com.arcanecore.compat.energizexp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.FileResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.MetadataSerializer;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import sun.reflect.ReflectionFactory;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bakes the packaged blockstate variants with Forge, without opening a client. */
public final class UltimateConverterModelSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        File jar = new File(args[0]);
        SimpleReloadableResourceManager resources = new SimpleReloadableResourceManager(new MetadataSerializer());
        prepareModelLoader(resources);
        ResourceLocation block = new ResourceLocation(EnerGizeXPConvertorCompat.ULTIMATE_ID);
        Map<ResourceLocation, TextureAtlasSprite> sprites = new HashMap<>();

        try (FileResourcePack pack = new FileResourcePack(jar)) {
            resources.reloadResources(Collections.singletonList(pack));
            new ModelLoader(resources, null, null);
            int northQuads = -1;
            for (EnumFacing facing : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.EAST,
                    EnumFacing.SOUTH, EnumFacing.WEST}) {
                ModelResourceLocation location = new ModelResourceLocation(block, "facing=" + facing.getName());
                IModel model = ModelLoaderRegistry.getModel(location);
                IBakedModel baked = model.bake(model.getDefaultState(), DefaultVertexFormats.ITEM,
                        texture -> sprites.computeIfAbsent(texture, TestSprite::new));
                int count = checkGeometry(baked.getQuads(null, null, 0), facing);
                boolean hasFront = false;
                for (EnumFacing side : EnumFacing.values()) {
                    List<BakedQuad> quads = baked.getQuads(null, side, 0);
                    count += checkGeometry(quads, facing);
                    for (BakedQuad quad : quads) {
                        if ("energizexp:blocks/xpconv_front_ultimate".equals(quad.getSprite().getIconName())) {
                            check(side == facing && quad.getFace() == facing, "front face rotated to " + facing);
                            hasFront = true;
                        }
                    }
                }
                check(hasFront, "front face is present: " + location);
                check(count > 6, "machine geometry is present: " + location);
                if (northQuads < 0) northQuads = count;
                check(count == northQuads, "all orientations retain the same faces: " + location);
            }
        }
        System.out.println("Ultimate converter: four centered block variants baked successfully.");
    }

    private static void prepareModelLoader(SimpleReloadableResourceManager resources) throws Exception {
        // Install only the client fields used by Forge's model-loader registry.
        // The normal constructor requires native LWJGL even without opening a window.
        Minecraft client = (Minecraft) ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(Minecraft.class, Object.class.getDeclaredConstructor())
                .newInstance();
        Field instance = Minecraft.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, client);
        Field manager = Minecraft.class.getDeclaredField("mcResourceManager");
        manager.setAccessible(true);
        manager.set(client, resources);
    }

    private static int checkGeometry(List<BakedQuad> quads, EnumFacing facing) {
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertexData();
            int stride = quad.getFormat().getIntegerSize();
            for (int vertex = 0; vertex < 4; vertex++) {
                for (int axis = 0; axis < 3; axis++) {
                    float coordinate = Float.intBitsToFloat(data[vertex * stride + axis]);
                    check(coordinate >= -0.0001f && coordinate <= 1.0001f,
                            facing + " vertex is outside its block: " + coordinate);
                }
            }
        }
        return quads.size();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class TestSprite extends TextureAtlasSprite {
        TestSprite(ResourceLocation location) {
            super(location.toString());
            setIconWidth(16);
            setIconHeight(16);
            initSprite(16, 16, 0, 0, false);
        }
    }
}
