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
        try {
            Class.forName(className, false, ArcaneCoreMixinPlugin.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
