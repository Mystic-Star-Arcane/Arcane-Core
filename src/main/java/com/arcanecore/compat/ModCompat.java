package com.arcanecore.compat;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.InvocationTargetException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;

import static com.arcanecore.compat.IntegrationRequirements.*;
import static com.arcanecore.compat.OptionalMod.*;

/** Runtime entry points, called only after Forge has assembled its mod list. */
public final class ModCompat {
    private static final EnumMap<OptionalMod, Boolean> LOADED = new EnumMap<>(OptionalMod.class);
    private static final Set<String> REGISTERED = new HashSet<>();

    private ModCompat() {
    }

    public static synchronized boolean loaded(OptionalMod mod) {
        Boolean result = LOADED.get(mod);
        if (result == null) {
            result = Loader.isModLoaded(mod.modId) && mod.isPresent(ModCompat.class.getClassLoader());
            LOADED.put(mod, result);
        }
        return result;
    }

    public static boolean enabled(Rule rule) {
        return rule.enabled(ModCompat::loaded);
    }

    /** Mirrors Forge's static subscriber registration without resolving absent integrations. */
    public static void registerSubscribers(boolean client) {
        register(TIME_BOTTLE, "com.arcanecore.TimeBottleIntegration");
        register(THERMAL_HAMMER_TOOLS, "com.arcanecore.thermal.ThermalHammerCompressionEvents");
        register(ASTRAL_RESEARCH, "com.arcanecore.compat.astralsorcery.AstralResearchEvents");
        register(BOTANIA_COLORS, "com.arcanecore.handler.SparkColorInteractionHandler");
        register(all(FFD), "com.arcanecore.compat.ffd.CoalRawOreDrops");
        register(all(FFD), "com.arcanecore.compat.ffd.UraniumIrradiumDrops");
        register(all(FFD), "com.arcanecore.compat.ffd.OsvDeepslateMissingMappings");
        register(all(FFD), "com.arcanecore.compat.ffd.SmokyCoalFuel");
        if (client) {
            register(TIME_BOTTLE, "com.arcanecore.TimeBottleClientEvents");
            register(all(BOTANIA), "com.arcanecore.client.PylonItemRendering$Botania");
            register(all(BOTANIA, BOTANIVERSE), "com.arcanecore.client.PylonItemRendering$Botaniverse");
        }
    }

    private static void register(Rule rule, String name) {
        if (!enabled(rule) || !REGISTERED.add(name)) return;
        try {
            MinecraftForge.EVENT_BUS.register(Class.forName(name, true, ModCompat.class.getClassLoader()));
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("Missing Arcane Core integration subscriber: " + name, error);
        }
    }

    public static void invoke(Rule rule, String name, String method) {
        if (!enabled(rule)) return;
        try {
            Class.forName(name, true, ModCompat.class.getClassLoader()).getMethod(method).invoke(null);
        } catch (InvocationTargetException error) {
            throw new IllegalStateException("Failed Arcane Core integration: " + name + "." + method, error.getCause());
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Missing Arcane Core integration entry point: " + name + "." + method, error);
        }
    }
}
