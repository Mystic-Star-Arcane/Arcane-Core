package com.arcanecore.client;

import com.arcanecore.compat.ffd.CoalSmokeNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Method;

/** Reuses FFD's actual particle renderer, including its particle-setting and distance limits. */
@SideOnly(Side.CLIENT)
public final class CoalSmokeParticles {
    private static Object proxy;
    private static Method spawnCampfireSmoke;

    private CoalSmokeParticles() {
    }

    public static void initialize() {
        if (!Loader.isModLoaded("farmers_future_delight")) {
            return;
        }
        try {
            ClassLoader loader = CoalSmokeParticles.class.getClassLoader();
            Class<?> mod = Class.forName("xy177.farmersfuturedelight.FarmerFutureDelight", true, loader);
            proxy = mod.getField("proxy").get(null);
            Class<?> commonProxy = Class.forName("xy177.farmersfuturedelight.proxy.CommonProxy", false, loader);
            spawnCampfireSmoke = commonProxy.getMethod("spawnCampfireSmoke", World.class,
                    double.class, double.class, double.class, boolean.class);
            CoalSmokeNetwork.setClientReceiver(CoalSmokeParticles::receive);
        } catch (ReflectiveOperationException error) {
            LogManager.getLogger("ArcaneCore coal smoke").error(
                    "Could not initialize FFD campfire smoke particles", error);
        }
    }

    private static void receive(CoalSmokeNetwork.SmokeMessage message) {
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.addScheduledTask(() -> {
            World world = minecraft.world;
            if (world == null || world.provider.getDimension() != message.dimension
                    || spawnCampfireSmoke == null || proxy == null) {
                return;
            }
            try {
                spawnCampfireSmoke.invoke(proxy, world, message.x(), message.y(), message.z(), false);
            } catch (ReflectiveOperationException error) {
                // Report an incompatible optional renderer once, rather than every five ticks.
                spawnCampfireSmoke = null;
                LogManager.getLogger("ArcaneCore coal smoke").error(
                        "Could not spawn FFD campfire smoke particle", error);
            }
        });
    }
}
