package com.arcanecore.compat.xray;

import com.arcanecore.client.AutoMiningInputBridge;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;

/** Exercise the real scheduler and release injection selectors without starting a game. */
public final class XRayAutoMiningSmokeTest {
    public static void main(String[] args) throws Exception {
        check(!AutoMiningInputBridge.handleMining(false), "no optional mod means no input interception");
        AutoMiningInputBridge.install(manual -> !manual);
        check(AutoMiningInputBridge.handleMining(false) && !AutoMiningInputBridge.handleMining(true),
                "the early bridge dispatches only when an integration installs a handler");
        Bootstrap.register();
        sequentialMining();
        harvestFailuresAndSessionReset();
        reachAndMovement();
        scanBoundsAndNegativeHeight();
        externalChainAndPause();
        rejectedAndChangingBlocks();
        shellCoverage();
        if (args.length == 2) verifyRelease(args[0], args[1]);
        System.out.println("XRay auto mining smoke test passed: sequential digs, reach, negative height, "
                + "scan budget, session exclusions, chain removal and release hooks.");
    }

    private static void sequentialMining() {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        BlockPos first = new BlockPos(1, 0, 0);
        BlockPos second = new BlockPos(2, 0, 0);
        world.blocks.put(first, Blocks.IRON_ORE.getDefaultState());
        world.blocks.put(second, Blocks.IRON_ORE.getDefaultState());
        world.hitsNeeded = 3;
        step(session, world, 35);
        check(world.broken.contains(first) && world.broken.contains(second), "both targets are mined");
        check(world.hits.size() == 6 && world.hits.subList(0, 3).stream().allMatch(first::equals)
                && world.hits.subList(3, 6).stream().allMatch(second::equals),
                "finish one block before hitting the next; never spread damage between targets");
    }

    private static void harvestFailuresAndSessionReset() {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        BlockPos ore = new BlockPos(1, 0, 0);
        world.blocks.put(ore, Blocks.IRON_ORE.getDefaultState());
        world.harvestable = false;
        step(session, world, 30);
        check(world.hits.isEmpty(), "an insufficient tool does not destroy an ore for no drops");
        world.harvestable = true;
        step(session, world, 30);
        check(world.hits.isEmpty(), "failed position is excluded for the rest of this XRay session");
        session.reset(world);
        step(session, world, 10);
        check(world.broken.contains(ore), "re-enabling XRay retries excluded positions");
    }

    private static void reachAndMovement() {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        BlockPos distant = new BlockPos(6, 0, 0);
        world.blocks.put(distant, Blocks.IRON_ORE.getDefaultState());
        step(session, world, 30);
        check(world.hits.isEmpty(), "never dig beyond the player's current reach");
        world.reach = 6;
        step(session, world, 25);
        check(world.broken.contains(distant), "an increased reach attribute extends the scan");
        world.blocks.put(distant, Blocks.IRON_ORE.getDefaultState());
        session.reset(world);
        world.hitsNeeded = 20;
        step(session, world, 12);
        int hits = world.hits.size();
        world.eyes = new Vec3d(100.5, 0.5, 0.5);
        step(session, world, 3);
        check(world.hits.size() == hits && world.cancels > 0, "moving out of range immediately stops damage");
        check(AutoMineSession.distanceSq(new Vec3d(0.5, 0.5, 0.5), new BlockPos(5, 0, 0)) == 20.25,
                "reach measures the face, rather than excluding a reachable block by its centre");
    }

    private static void scanBoundsAndNegativeHeight() {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        world.eyes = new Vec3d(0.5, -30.5, 0.5);
        BlockPos ore = new BlockPos(1, -31, 0);
        world.blocks.put(ore, Blocks.IRON_ORE.getDefaultState());
        world.blocks.put(new BlockPos(0, -31, 1), Blocks.DIAMOND_ORE.getDefaultState());
        step(session, world, 20);
        check(world.broken.size() == 1 && world.broken.contains(ore), "negative Y and the XRay filter are respected");
        session.reset(world);
        world.reach = 1000;
        step(session, world, 10);
        check(world.maxLoadedChecks <= AutoMineSession.SCAN_BUDGET,
                "even huge reach has a fixed per-tick position-check budget");
        world.unloaded = true;
        session.reset(world);
        int reads = world.stateReads;
        step(session, world, 5);
        check(world.stateReads == reads, "unloaded positions are never read or force-loaded");
    }

    private static void externalChainAndPause() {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        BlockPos first = new BlockPos(1, 0, 0);
        BlockPos next = new BlockPos(2, 0, 0);
        world.blocks.put(first, Blocks.IRON_ORE.getDefaultState());
        world.blocks.put(next, Blocks.IRON_ORE.getDefaultState());
        world.hitsNeeded = 10;
        step(session, world, 1);
        world.blocks.remove(first); // An excavation mod can remove the current target itself.
        step(session, world, 1);
        check(world.hits.size() == 1, "chain removal does not hit a second target in the same tick");
        step(session, world, 15);
        check(world.broken.contains(next), "resume after an externally removed target");
        session.reset(world);
        world.blocks.put(first, Blocks.IRON_ORE.getDefaultState());
        step(session, world, 1);
        int cancels = world.cancels;
        session.release();
        check(world.cancels == cancels, "manual handoff does not abort the user's newly started attack");
        session.reset(null); // Disconnect/dimension change must not send a packet into the new world.
    }

    private static void rejectedAndChangingBlocks() {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        BlockPos ore = new BlockPos(1, 0, 0);
        world.blocks.put(ore, Blocks.IRON_ORE.getDefaultState());
        world.reject = true;
        step(session, world, 30);
        check(world.hits.size() == 1, "a rejected attack is not spammed repeatedly");
        world.reject = false;
        session.reset(world);
        world.lightOnHit = true;
        world.hitsNeeded = 3;
        step(session, world, 20);
        check(world.broken.contains(ore), "a block state change on hit does not cancel a valid ongoing dig");
    }

    private static void shellCoverage() throws Exception {
        AutoMineSession session = new AutoMineSession();
        Fake world = new Fake();
        session.tick(world); // Initialise the origin, then inspect a fresh scan's first 7x7x7 positions.
        session.reset(world);
        java.lang.reflect.Field origin = AutoMineSession.class.getDeclaredField("scanOrigin");
        origin.setAccessible(true);
        origin.set(session, BlockPos.ORIGIN);
        java.lang.reflect.Field shell = AutoMineSession.class.getDeclaredField("shell");
        shell.setAccessible(true);
        shell.setInt(session, 0);
        java.lang.reflect.Field index = AutoMineSession.class.getDeclaredField("shellIndex");
        index.setAccessible(true);
        index.setLong(session, 0);
        Method next = AutoMineSession.class.getDeclaredMethod("nextPosition");
        next.setAccessible(true);
        Set<BlockPos> positions = new HashSet<>();
        for (int i = 0; i < 343; i++) positions.add((BlockPos) next.invoke(session));
        check(positions.size() == 343, "expanding shells have no duplicate positions");
        for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) for (int z = -3; z <= 3; z++) {
            check(positions.contains(new BlockPos(x, y, z)), "scan never skips a shell face or corner");
        }
    }

    private static void verifyRelease(String xrayPath, String releasePath) throws Exception {
        try (JarFile xray = new JarFile(xrayPath); JarFile release = new JarFile(releasePath)) {
            ClassNode controller = read(xray, "com/xray/xray/Controller.class");
            Set<String> methods = new HashSet<>();
            for (MethodNode method : controller.methods) methods.add(method.name + method.desc);
            check(methods.contains("drawOres()Z") && methods.contains("getBlockStore()Lcom/xray/store/BlockStore;"),
                    "installed XRay has the required public state/filter API");
            ClassNode sessionHook = read(release, "com/arcanecore/mixin/XRayAutoMiningSessionMixin.class");
            int targets = 0;
            for (MethodNode method : sessionHook.methods) {
                if (method.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    if (!annotation.desc.endsWith("/Inject;")) continue;
                    for (Object selector : (List<?>) value(annotation, "method")) {
                        check(methods.contains(selector), "XRay session-reset target exists in actual dependency: " + selector);
                        targets++;
                    }
                }
            }
            check(targets == 2, "toggle and shutdown both reset the skip list");
            ClassNode inputHook = read(release, "com/arcanecore/mixin/AutoMiningInputMixin.class");
            boolean srg = false;
            for (MethodNode method : inputHook.methods) {
                if (method.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    if (annotation.desc.endsWith("/Inject;")) {
                        srg |= ((List<?>) value(annotation, "method")).contains("func_147115_a(Z)V");
                    }
                }
            }
            check(srg, "release hook includes the production SRG input-loop name");
            ClassNode client = read(release, "com/arcanecore/client/XRayAutoMining$MiningAccess.class");
            boolean vanillaDamage = false;
            boolean actualReach = false;
            for (MethodNode method : client.methods) for (org.objectweb.asm.tree.AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                vanillaDamage |= call.owner.equals("net/minecraft/client/multiplayer/PlayerControllerMP")
                        && call.name.equals("func_180512_c");
                actualReach |= call.owner.equals("net/minecraft/client/multiplayer/PlayerControllerMP")
                        && call.name.equals("func_78757_d");
            }
            check(vanillaDamage && actualReach, "release uses reobfuscated vanilla digging and reach methods");
            check(release.getJarEntry("com/arcanecore/mixin/XRayWorldRegionHeightMixin.class") != null,
                    "release contains the XRay world-height hook");
            check(release.getJarEntry("com/arcanecore/mixin/XRayRenderEnqueueHeightMixin.class") != null,
                    "release contains the XRay storage-index hook");
            check(release.getJarEntry("com/arcanecore/mixin/XRayControllerVerticalScanMixin.class") != null,
                    "release contains the XRay vertical refresh hook");
            try (InputStream stream = release.getInputStream(release.getJarEntry("mixins.arcane_core.xray.json"))) {
                JsonObject config = new JsonParser().parse(new InputStreamReader(stream, "UTF-8")).getAsJsonObject();
                check(config.getAsJsonArray("mixins").size() == 0 && config.getAsJsonArray("client").size() == 4,
                        "XRay mixins are client-only, not installed on dedicated servers");
            }
            check(release.getManifest().getMainAttributes().getValue("MixinConfigs")
                    .contains("mixins.arcane_core.input.json"), "Minecraft input hook is loaded early, before Minecraft itself");
            try (InputStream stream = release.getInputStream(release.getJarEntry("mixins.arcane_core.input.json"))) {
                JsonObject config = new JsonParser().parse(new InputStreamReader(stream, "UTF-8")).getAsJsonObject();
                check(config.getAsJsonArray("mixins").size() == 0 && config.getAsJsonArray("client").size() == 1,
                        "early input hook is also client-only");
            }
        }
        System.out.println("Installed XRay API and reobfuscated auto-mining release hooks verified.");
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (InputStream stream = jar.getInputStream(jar.getJarEntry(name))) {
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation value: " + key);
    }

    private static void step(AutoMineSession session, Fake world, int ticks) {
        for (int i = 0; i < ticks; i++) {
            world.loadedChecks = 0;
            int before = world.hits.size();
            session.tick(world);
            check(world.hits.size() - before <= 1, "at most one damage call per tick");
            world.maxLoadedChecks = Math.max(world.maxLoadedChecks, world.loadedChecks);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Fake implements AutoMineSession.Access {
        private final Map<BlockPos, IBlockState> blocks = new HashMap<>();
        private final Map<BlockPos, Integer> damage = new HashMap<>();
        private final List<BlockPos> hits = new ArrayList<>();
        private final Set<BlockPos> broken = new HashSet<>();
        private Vec3d eyes = new Vec3d(0.5, 0.5, 0.5);
        private double reach = 4.5;
        private boolean harvestable = true;
        private boolean unloaded;
        private boolean reject;
        private boolean lightOnHit;
        private boolean mining;
        private int hitsNeeded = 1;
        private int cancels;
        private int loadedChecks;
        private int maxLoadedChecks;
        private int stateReads;

        @Override public Vec3d eyes() { return eyes; }
        @Override public double reach() { return reach; }
        @Override public boolean loaded(BlockPos pos) { loadedChecks++; return !unloaded; }
        @Override public IBlockState state(BlockPos pos) { stateReads++; return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
        @Override public boolean highlighted(IBlockState state) { return state.getBlock() == Blocks.IRON_ORE; }
        @Override public boolean canHarvest(BlockPos pos, IBlockState state) { return harvestable; }
        @Override public float progress(BlockPos pos, IBlockState state) { return 1.0F / hitsNeeded; }
        @Override public boolean damage(BlockPos pos) {
            hits.add(pos);
            if (reject) return false;
            mining = true;
            int amount = damage.getOrDefault(pos, 0) + 1;
            damage.put(pos, amount);
            if (lightOnHit && amount == 1) blocks.put(pos, Blocks.LIT_REDSTONE_ORE.getDefaultState());
            if (amount >= hitsNeeded) { blocks.remove(pos); broken.add(pos); mining = false; }
            return true;
        }
        @Override public boolean isMining() { return mining; }
        @Override public void cancel() { cancels++; mining = false; }
    }
}
