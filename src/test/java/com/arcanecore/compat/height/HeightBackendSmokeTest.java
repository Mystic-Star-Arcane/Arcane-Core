package com.arcanecore.compat.height;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;

/** Standalone regression test; no Minecraft client or server is started. */
public final class HeightBackendSmokeTest {
    public static void main(String[] args) throws Exception {
        check(HeightBackend.choose(false, false) == HeightBackend.VANILLA, "vanilla");
        check(HeightBackend.choose(true, false) == HeightBackend.CAVE_BIOMES, "cave only");
        check(HeightBackend.choose(false, true) == HeightBackend.FARMERS_FUTURE_DELIGHT,
                "FFD only");
        check(HeightBackend.choose(true, true) == HeightBackend.CAVE_BIOMES,
                "cave must win when both exist");

        String biomeMixin = "com.arcanecore.mixin.CaveBiomesSurfaceBiomeWorldMixin";
        String cncMixin = "com.arcanecore.mixin.CavesNotCliffsSurfaceRuleBiomeMixin";
        String boatMixin = "com.arcanecore.mixin.CaveBiomesFluidloggedBoatMixin";
        String unrelated = "com.arcanecore.mixin.ActiniumPixelPackReadMixin";
        check(!HeightBackend.shouldApplyMixin(biomeMixin, false, true, false), "FFD biome isolation");
        check(!HeightBackend.shouldApplyMixin(biomeMixin, false, false, false), "vanilla isolation");
        check(HeightBackend.shouldApplyMixin(biomeMixin, true, true, true), "cave priority");
        check(!HeightBackend.shouldApplyMixin(cncMixin, true, true, false), "CNC optional");
        check(HeightBackend.shouldApplyMixin(cncMixin, true, true, true), "CNC present");
        check(!HeightBackend.shouldApplyMixin(boatMixin, true, true, true), "FFD boat deduplication");
        check(HeightBackend.shouldApplyMixin(boatMixin, true, false, true), "cave boat fix");
        check(HeightBackend.shouldApplyMixin(unrelated, false, false, false), "unrelated mixin");

        if (args.length == 2) {
            URL cave = new File(args[0]).toURI().toURL();
            URL ffd = new File(args[1]).toURI().toURL();
            try (URLClassLoader empty = new URLClassLoader(new URL[0], null);
                 URLClassLoader caveOnly = new URLClassLoader(new URL[] {cave}, null);
                 URLClassLoader ffdOnly = new URLClassLoader(new URL[] {ffd}, null);
                 URLClassLoader both = new URLClassLoader(new URL[] {cave, ffd}, null)) {
                check(HeightBackend.detect(empty) == HeightBackend.VANILLA, "empty classpath");
                check(HeightBackend.detect(caveOnly) == HeightBackend.CAVE_BIOMES, "cave jar");
                check(HeightBackend.detect(ffdOnly) == HeightBackend.FARMERS_FUTURE_DELIGHT,
                        "FFD jar");
                check(HeightBackend.detect(both) == HeightBackend.CAVE_BIOMES, "both jars");
            }
        }
        System.out.println("Height backend selection and mixin isolation passed.");
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
