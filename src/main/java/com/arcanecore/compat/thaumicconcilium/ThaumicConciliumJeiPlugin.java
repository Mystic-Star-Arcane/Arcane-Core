package com.arcanecore.compat.thaumicconcilium;

import com.arcanecore.compat.IntegrationRequirements;
import com.arcanecore.compat.ModCompat;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;

/** JEI can discover this entry point even when the Thaumcraft integrations are absent. */
@JEIPlugin
public final class ThaumicConciliumJeiPlugin implements IModPlugin {
    public static IJeiRuntime runtime;

    @Override
    public void register(IModRegistry registry) {
        if (ModCompat.enabled(IntegrationRequirements.CONCILIUM_JEI)) {
            Delegate.INSTANCE.register(registry);
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        if (ModCompat.enabled(IntegrationRequirements.CONCILIUM_JEI)) {
            runtime = jeiRuntime;
            Delegate.INSTANCE.onRuntimeAvailable(jeiRuntime);
        }
    }

    private static final class Delegate {
        private static final IModPlugin INSTANCE = new ThaumicConciliumJeiIntegration();
    }
}
