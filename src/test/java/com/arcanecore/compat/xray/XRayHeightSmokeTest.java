package com.arcanecore.compat.xray;

import com.xray.reference.block.BlockData;
import com.xray.reference.block.BlockInfo;
import com.xray.utils.OutlineColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;

/** Covers FFD's negative-section layout using real chunk sections and the installed XRay API. */
public final class XRayHeightSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        bounds();
        ffdStorage();
        filterAndEdges();
        verifyRelease(args[0], args[1]);
        if (args.length > 2) verifyFfd(args[2]);
        System.out.println("XRay FFD height smoke test passed: negative sections, zero crossing, high sections, "
                + "unchanged vanilla range, filters, clipping and actual injection targets.");
    }

    private static void bounds() {
        check(Arrays.equals(XRayHeightScan.verticalBounds(-32, -64, 320), new int[]{-64, 0}),
                "negative player Y includes the bottom of FFD and crosses zero");
        check(Arrays.equals(XRayHeightScan.verticalBounds(0, -64, 320), new int[]{-64, 32}),
                "a player at zero sees nearby negative blocks");
        check(Arrays.equals(XRayHeightScan.verticalBounds(300, -64, 320), new int[]{208, 319}),
                "FFD's upper sections are not truncated to 255");
        check(Arrays.equals(XRayHeightScan.verticalBounds(64, 0, 256), new int[]{0, 96}),
                "vanilla dimensions retain the original window");
        check(XRayFfdHeight.minY(null) == 0 && XRayFfdHeight.maxYExclusive(null) == 256,
                "no world/provider safely defaults to vanilla");
    }

    private static void ffdStorage() {
        ExtendedBlockStorage[] storage = new ExtendedBlockStorage[24];
        int[] ys = {-64, -33, -1, 0, 31, 255, 256, 319};
        for (int y : ys) {
            int index = y < 0 ? 16 + ((y + 64) >> 4) : y < 256 ? y >> 4 : 20 + ((y - 256) >> 4);
            if (storage[index] == null) storage[index] = new ExtendedBlockStorage(y & ~15, false);
            storage[index].set(2, y & 15, 3, Blocks.IRON_ORE.getDefaultState());
        }
        List<BlockInfo> found = append(storage, -64, 319, selection(), false);
        Set<BlockPos> expected = new HashSet<>();
        for (int y : ys) expected.add(new BlockPos(-30, y, 51));
        check(positions(found).equals(expected), "read true Y, not the index, for all FFD storage sections");
        check(positions(append(storage, -64, -1, selection(), false)).size() == 3,
                "a below-zero scan includes only the three negative ores");
        check(positions(append(storage, 0, 255, selection(), false)).size() == 3,
                "surface sections are not shifted by the negative-section count");
        check(positions(append(storage, 256, 319, selection(), false)).size() == 2,
                "upper FFD sections retain their actual coordinates");
        Collections.reverse(Arrays.asList(storage));
        check(positions(append(storage, -64, 319, selection(), false)).equals(expected),
                "section coordinate lookup does not depend on array order");
    }

    private static void filterAndEdges() {
        ExtendedBlockStorage section = new ExtendedBlockStorage(-16, false);
        section.set(2, 15, 3, Blocks.IRON_ORE.getDefaultState());
        section.set(3, 15, 3, Blocks.DIAMOND_ORE.getDefaultState());
        section.set(4, 15, 3, Blocks.STONE.getDefaultState());
        section.set(5, 15, 3, Blocks.STONE.getStateFromMeta(1));
        section.set(6, 15, 3, Blocks.COAL_ORE.getDefaultState());
        Map<String, BlockData> selected = new HashMap<>();
        add(selected, Blocks.IRON_ORE.getDefaultState(), true);
        add(selected, Blocks.DIAMOND_ORE.getDefaultState(), false);
        add(selected, Blocks.STONE.getDefaultState(), true);
        add(selected, Blocks.STONE.getStateFromMeta(1), false);
        add(selected, Blocks.COAL_ORE.getDefaultState(), true);
        List<BlockInfo> found = append(new ExtendedBlockStorage[]{section}, -1, -1,
                new XRayHeightScan.Selection(selected, Collections.singleton(Blocks.COAL_ORE)), true);
        check(positions(found).equals(new HashSet<>(Arrays.asList(new BlockPos(-30, -1, 51),
                new BlockPos(-28, -1, 51)))), "same enabled/exact-state/default/blacklist rules as XRay");
        check(found.get(0).color[0] == 12 && found.get(0).alpha > 0 && found.get(0).alpha <= 255,
                "keep configured colors and distance fade below zero");
        check(append(new ExtendedBlockStorage[]{section}, 0, 15, selection(), false).isEmpty(),
                "vertical clipping does not scan neighboring sections");
        List<BlockInfo> clipped = new ArrayList<>();
        XRayHeightScan.appendSections(new ExtendedBlockStorage[]{section}, -2, 3,
                -29, -29, -16, -1, 51, 51, selection(), new Vec3d(0, 0, 0), 16, false, clipped);
        check(clipped.isEmpty(), "horizontal clipping is correct in negative chunks");
        Thread.currentThread().interrupt();
        try {
            check(append(new ExtendedBlockStorage[]{section}, -16, -1, selection(), false).isEmpty(),
                    "cancelled XRay worker stops before scanning a section");
        } finally {
            Thread.interrupted();
        }
    }

    private static List<BlockInfo> append(ExtendedBlockStorage[] sections, int minY, int maxY,
            XRayHeightScan.Selection selection, boolean fade) {
        List<BlockInfo> found = new ArrayList<>();
        XRayHeightScan.appendSections(sections, -2, 3, -32, -17, minY, maxY, 48, 63,
                selection, new Vec3d(-30, -1, 50), 16, fade, found);
        return found;
    }

    private static XRayHeightScan.Selection selection() {
        Map<String, BlockData> map = new HashMap<>();
        add(map, Blocks.IRON_ORE.getDefaultState(), true);
        return new XRayHeightScan.Selection(map, Collections.emptyList());
    }

    private static void add(Map<String, BlockData> map, IBlockState state, boolean enabled) {
        String key = state.toString();
        map.put(key, new BlockData(key, "test", 0, new OutlineColor(12, 34, 56),
                ItemStack.EMPTY, enabled, 0));
    }

    private static Set<BlockPos> positions(List<BlockInfo> found) {
        Set<BlockPos> result = new HashSet<>();
        for (BlockInfo block : found) result.add(new BlockPos(block.getX(), block.getY(), block.getZ()));
        check(found.size() == result.size(), "no duplicate outline positions");
        return result;
    }

    private static void verifyRelease(String xrayPath, String releasePath) throws Exception {
        try (JarFile xray = new JarFile(xrayPath); JarFile release = new JarFile(releasePath)) {
            for (String[] hook : new String[][]{
                    {"XRayWorldRegionHeightMixin", "com/xray/utils/WorldRegion.class"},
                    {"XRayRenderEnqueueHeightMixin", "com/xray/xray/RenderEnqueue.class"},
                    {"XRayControllerVerticalScanMixin", "com/xray/xray/Controller.class"}}) {
                ClassNode target = read(xray, hook[1]);
                ClassNode mixin = read(release, "com/arcanecore/mixin/" + hook[0] + ".class");
                int checked = 0;
                for (MethodNode handler : mixin.methods) {
                    if (handler.visibleAnnotations == null) continue;
                    for (AnnotationNode annotation : handler.visibleAnnotations) {
                        if (!annotation.desc.endsWith("/Inject;")) continue;
                        for (Object selector : (List<?>) value(annotation, "method")) {
                            check(target.methods.stream().anyMatch(method -> selector.equals(method.name + method.desc)),
                                    "installed XRay contains exact injection target " + selector);
                            checked++;
                        }
                        if (!hook[0].equals("XRayWorldRegionHeightMixin")) {
                            check(Boolean.TRUE.equals(value(annotation, "cancellable")),
                                    "scan replacement and vertical refresh callbacks are cancellable");
                        }
                    }
                }
                for (FieldNode field : mixin.fields) {
                    if (field.visibleAnnotations == null || field.visibleAnnotations.stream()
                            .noneMatch(annotation -> annotation.desc.endsWith("/Shadow;"))) continue;
                    check(target.fields.stream().anyMatch(candidate -> candidate.name.equals(field.name)
                            && candidate.desc.equals(field.desc)), "actual XRay shadow field " + field.name);
                }
                check(checked == 1, "one exact height injection for " + hook[0]);
            }
        }
        System.out.println("XRay height: constructor, scanner, vertical movement and shadow fields verified in installed JAR.");
    }

    private static void verifyFfd(String path) throws Exception {
        try (JarFile ffd = new JarFile(path)) {
            ClassNode hooks = read(ffd, "xy177/farmersfuturedelight/core/FFDHeightHooks.class");
            for (String name : new String[]{"minY", "maxYExclusive"}) {
                check(hooks.methods.stream().anyMatch(method -> name.equals(method.name)
                        && "(Lnet/minecraft/world/World;)I".equals(method.desc)
                        && (method.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC))
                                == (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC)),
                        "installed FFD exposes the queried world height API: " + name);
            }
        }
        System.out.println("Installed FFD world-height API verified; no CaveBiomesAPI dependency is used.");
    }

    private static ClassNode read(JarFile jar, String path) throws Exception {
        try (InputStream stream = jar.getInputStream(jar.getJarEntry(path))) {
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }

    private static Object value(AnnotationNode annotation, String name) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (name.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation field: " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
