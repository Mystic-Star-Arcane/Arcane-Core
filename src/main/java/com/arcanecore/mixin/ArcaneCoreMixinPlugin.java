package com.arcanecore.mixin;

import com.arcanecore.compat.height.HeightBackend;
import com.arcanecore.compat.IntegrationRequirements;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.launchwrapper.Launch;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Checks every integration without loading optional mod classes or Forge's mod list. */
public final class ArcaneCoreMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        ClassLoader loader = Launch.classLoader != null
                ? Launch.classLoader : ArcaneCoreMixinPlugin.class.getClassLoader();
        IntegrationRequirements.Rule rule = IntegrationRequirements.forMixin(mixinClassName);
        if (rule == null || !rule.enabled(mod -> mod.isPresent(loader))) {
            return false;
        }
        if (mixinClassName.contains(".CaveBiomes")
                || mixinClassName.contains(".CavesNotCliffs")) {
            // The Forge mod list can still be uninitialized here. Test the
            // launch class path, without loading either optional provider.
            if (!HeightBackend.shouldApplyMixin(mixinClassName,
                    HeightBackend.hasResource(loader, HeightBackend.CAVE_BIOMES_API),
                    HeightBackend.hasResource(loader, HeightBackend.FFD_HEIGHT_HOOKS),
                    HeightBackend.hasResource(loader, HeightBackend.CAVES_NOT_CLIFFS))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }
    @Override
    public List<String> getMixins() {
        // Filter before Mixin constructs MixinInfo: shouldApplyMixin alone is
        // too late to prevent preparation from inspecting a missing target.
        try (InputStream source = ArcaneCoreMixinPlugin.class.getResourceAsStream("/mixins.arcane_core.json")) {
            if (source == null) throw new IllegalStateException("Missing Arcane Core mixin configuration");
            JsonObject config = new JsonParser().parse(new InputStreamReader(source, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            List<String> selected = new ArrayList<>();
            select(config, "integrationMixins", selected);
            if (MixinEnvironment.getCurrentEnvironment().getSide() == MixinEnvironment.Side.CLIENT) {
                select(config, "integrationClient", selected);
            }
            return selected;
        } catch (IOException error) {
            throw new IllegalStateException("Unable to read Arcane Core integration mixins", error);
        }
    }

    private void select(JsonObject config, String group, List<String> selected) {
        for (JsonElement element : config.getAsJsonArray(group)) {
            String name = element.getAsString();
            if (IntegrationRequirements.forMixin(name) == null) {
                throw new IllegalStateException("Missing integration requirements for mixin: " + name);
            }
            if (shouldApplyMixin("", "com.arcanecore.mixin." + name)) selected.add(name);
        }
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass,
                         String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass,
                          String mixinClassName, IMixinInfo mixinInfo) {
    }
}
