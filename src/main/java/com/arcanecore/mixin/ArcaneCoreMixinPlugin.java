package com.arcanecore.mixin;

import com.arcanecore.compat.height.HeightBackend;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.common.Loader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Applies Botania compatibility mixins only when Botania is installed. */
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
        if (mixinClassName.contains(".CaveBiomes")
                || mixinClassName.contains(".CavesNotCliffs")) {
            // The Forge mod list can still be uninitialized here. Test the
            // launch class path, without loading either optional provider.
            ClassLoader loader = Launch.classLoader != null
                    ? Launch.classLoader : ArcaneCoreMixinPlugin.class.getClassLoader();
            if (!HeightBackend.shouldApplyMixin(mixinClassName,
                    HeightBackend.hasResource(loader, HeightBackend.CAVE_BIOMES_API),
                    HeightBackend.hasResource(loader, HeightBackend.FFD_HEIGHT_HOOKS),
                    HeightBackend.hasResource(loader, HeightBackend.CAVES_NOT_CLIFFS))) {
                return false;
            }
        }
        if (mixinClassName.endsWith(".XNetControllerPowerMixin")) {
            // This mixin uses a string target and @Pseudo, so Mixin safely
            // ignores it when XNet is absent.  Loader is not initialized yet
            // while Forge's registry classes are being transformed.
            return true;
        }
        if (mixinClassName.contains(".EnerGizeXP")) {
            // The optional EnerGizeXP targets are string-based @Pseudo mixins.
            // Do not query Loader during early class transformation: its
            // namedMods map is still null at that point.
            return true;
        }
        if (mixinClassName.endsWith(".CherryWorldHelperMixin")) {
            return arcaneCore$isModLoaded("suikecherry");
        }
        return true;
    }

    private static boolean arcaneCore$isModLoaded(String modId) {
        try {
            return Loader.isModLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }
    @Override
    public List<String> getMixins() {
        return null;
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
