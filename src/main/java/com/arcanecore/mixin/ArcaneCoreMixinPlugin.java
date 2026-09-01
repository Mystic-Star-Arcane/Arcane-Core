package com.arcanecore.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Applies Botania compatibility mixins only when Botania is installed. */
public final class ArcaneCoreMixinPlugin implements IMixinConfigPlugin {
    private static final String EXOFLAME_MIXIN = "ExoflameSmelterMixin";
    private static final String EXOFLAME_API =
            "vazkii.botania.api.item.IExoflameHeatable";
    private boolean botaniaPresent;

    @Override
    public void onLoad(String mixinPackage) {
        botaniaPresent = isClassPresent(EXOFLAME_API);
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return !mixinClassName.endsWith("ExoflameSmelterMixin") || botaniaPresent;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        if (!botaniaPresent) {
            botaniaPresent = isClassPresent(EXOFLAME_API);
        }
        return botaniaPresent
                ? Collections.singletonList(EXOFLAME_MIXIN)
                : Collections.emptyList();
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass,
                         String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass,
                          String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static boolean isClassPresent(String className) {
        String resourceName = className.replace('.', '/') + ".class";
        ClassLoader[] classLoaders = {
                Thread.currentThread().getContextClassLoader(),
                ArcaneCoreMixinPlugin.class.getClassLoader(),
                ClassLoader.getSystemClassLoader()
        };

        for (ClassLoader classLoader : classLoaders) {
            if (classLoader == null) {
                continue;
            }
            try {
                if (classLoader.getResource(resourceName) != null) {
                    return true;
                }
                Class.forName(className, false, classLoader);
                return true;
            } catch (ClassNotFoundException | LinkageError ignored) {
                // Try the next class loader. Optional Botania support must not prevent startup.
            }
        }

        return false;
    }
}
