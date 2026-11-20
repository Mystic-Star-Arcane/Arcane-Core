import com.arcanecore.mixin.CTMMetadataFailureCacheMixin;
import com.arcanecore.mixin.FFDWaterloggedModelIndexMixin;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Set;

/** Calls the compiled injection handlers without launching a Minecraft client. */
public final class ModelHotspotSmoke {
    public static void main(String[] args) throws Exception {
        preservesFailureContractAndReloads();
        preservesWaterloggedSelectionAndRegistration();
        System.out.println("PASS: CTM failed metadata reuse/reload and FFD model selection/registration invalidation");
    }

    private static void preservesFailureContractAndReloads() throws Exception {
        Method remember = accessible(CTMMetadataFailureCacheMixin.class, "arcaneCore$rememberFailedMetadata",
                String.class, Throwable.class, ResourceLocation.class);
        Method lookup = accessible(CTMMetadataFailureCacheMixin.class, "arcaneCore$reuseFailedMetadata",
                ResourceLocation.class, CallbackInfoReturnable.class);
        Method clear = accessible(CTMMetadataFailureCacheMixin.class, "arcaneCore$clearFailedMetadata", CallbackInfo.class);
        ResourceLocation resource = new ResourceLocation("ecoaeextension:textures/blocks/bloom/led_static.png");
        Throwable parseFailure = new IllegalArgumentException("Invalid block layer given: BLOOM");
        IOException first = (IOException) remember.invoke(null, "metadata parse failed", parseFailure, resource);
        for (int repeat = 0; repeat < 10000; repeat++) {
            try {
                lookup.invoke(null, resource, new CallbackInfoReturnable<Object>("getMetadata", false));
                throw new AssertionError("A previous metadata failure was parsed again");
            } catch (InvocationTargetException expected) {
                check(expected.getCause() == first, "cached error or original cause changed");
            }
        }
        check(first.getCause() == parseFailure, "CTM parse cause was lost");
        lookup.invoke(null, new ResourceLocation("other:valid.png"), new CallbackInfoReturnable<Object>("getMetadata", false));
        clear.invoke(null, new CallbackInfo("invalidateCaches", false));
        lookup.invoke(null, resource, new CallbackInfoReturnable<Object>("getMetadata", false));
        check(remember.invoke(null, "new pack", parseFailure, resource) != first, "reload reused an old failed resource");
        clear.invoke(null, new CallbackInfo("invalidateCaches", false));
    }

    private static void preservesWaterloggedSelectionAndRegistration() throws Exception {
        Set<Block> blocks = Collections.newSetFromMap(new IdentityHashMap<Block, Boolean>());
        Set<ResourceLocation> models = new LinkedHashSet<>();
        Field blockField = FFDWaterloggedModelIndexMixin.class.getDeclaredField("RENDERED_BLOCKS");
        Field modelField = FFDWaterloggedModelIndexMixin.class.getDeclaredField("RENDERED_MODELS");
        blockField.setAccessible(true);
        modelField.setAccessible(true);
        blockField.set(null, blocks);
        modelField.set(null, models);
        Method lookup = accessible(FFDWaterloggedModelIndexMixin.class, "arcaneCore$lookupRenderedModel",
                ResourceLocation.class, CallbackInfoReturnable.class);
        Method invalidate = accessible(FFDWaterloggedModelIndexMixin.class, "arcaneCore$invalidateBlockNames", CallbackInfo.class);
        for (int i = 0; i < 256; i++) blocks.add(new Block("registered:block_" + i));
        blocks.add(new Block(null));
        models.add(new ResourceLocation("custom:explicit"));
        // The upstream API uses base ResourceLocation equality, so explicitly
        // registering a ModelResourceLocation must not match its base location.
        models.add(new ModelResourceLocation("custom:variant_only", "facing=north"));
        invalidate.invoke(null, new CallbackInfo("registerRenderedBlock", false));
        for (int i = 0; i < 512; i++) {
            for (String variant : new String[] { "inventory", "facing=east", "waterlogged=true" }) {
                ResourceLocation key = new ModelResourceLocation("registered:block_" + i, variant);
                check(matches(lookup, key) == reference(blocks, models, key), "model variant changed: " + key);
            }
        }
        for (ResourceLocation key : new ResourceLocation[] { null, new ResourceLocation("custom:explicit"),
                new ResourceLocation("custom:variant_only"), new ResourceLocation("unregistered:block_0") }) {
            check(matches(lookup, key) == reference(blocks, models, key), "custom/null selection changed");
        }
        Block added = new Block("late:registered");
        check(!matches(lookup, added.getRegistryName()), "absent block matched");
        blocks.add(added);
        invalidate.invoke(null, new CallbackInfo("registerRenderedBlock", false));
        check(matches(lookup, added.getRegistryName()), "late registration was not indexed");
        blocks.remove(added);
        invalidate.invoke(null, new CallbackInfo("unregisterRenderedBlock", false));
        check(!matches(lookup, added.getRegistryName()), "unregistered block remained indexed");
        models.remove(new ResourceLocation("custom:explicit"));
        invalidate.invoke(null, new CallbackInfo("unregisterRenderedModel", false));
        check(!matches(lookup, new ResourceLocation("custom:explicit")), "unregistered explicit model matched");
    }

    private static boolean matches(Method lookup, ResourceLocation key) throws Exception {
        CallbackInfoReturnable<Boolean> result = new CallbackInfoReturnable<>("isRenderedModel", true);
        lookup.invoke(null, key, result);
        check(result.isCancelled(), "old linear scan would still run");
        return result.getReturnValue();
    }

    private static boolean reference(Set<Block> blocks, Set<ResourceLocation> models, ResourceLocation key) {
        if (key == null) return false;
        if (models.contains(new ResourceLocation(key.getResourceDomain(), key.getResourcePath()))) return true;
        for (Block block : blocks) {
            ResourceLocation name = block.getRegistryName();
            if (name != null && name.getResourceDomain().equals(key.getResourceDomain())
                    && name.getResourcePath().equals(key.getResourcePath())) return true;
        }
        return false;
    }

    private static Method accessible(Class<?> type, String name, Class<?>... parameters) throws Exception {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
