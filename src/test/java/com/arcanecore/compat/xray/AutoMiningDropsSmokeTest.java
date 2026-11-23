package com.arcanecore.compat.xray;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.List;
import java.util.UUID;
import java.util.jar.JarFile;

/** Server attribution, negative height, unchanged item data and actual production injection targets. */
public final class AutoMiningDropsSmokeTest {
    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final BlockPos ORE = new BlockPos(17, -40, -3);

    public static void main(String[] args) throws Exception {
        attribution();
        cancellationAndExpiry();
        cleanupAndBound();
        packetRoundTrip();
        Bootstrap.register();
        randomSpawnOffsets();
        relocation();
        if (args.length > 0) verifyRelease(args[0], args.length > 1 ? args[1] : null);
        System.out.println("Auto mining drops passed: confirmed auto-only attribution, delayed chain drops, "
                + "random spawn offsets above/below zero, bounded lifetime, unchanged stack/NBT/pickup delay and untouched XP.");
    }

    private static void attribution() {
        AutoMiningDropTracker tracker = new AutoMiningDropTracker();
        check(!tracker.harvest(ALICE, 0, ORE, 1), "manual mining is not attributed");
        tracker.target(ALICE, 0, ORE, 1);
        check(tracker.owner(0, ORE, 1) == null, "a target packet alone never moves items");
        check(!tracker.harvest(BOB, 0, ORE, 1), "another player is not marked automatic");
        check(!tracker.harvest(ALICE, -1, ORE, 1), "the dimension must match");
        check(!tracker.harvest(ALICE, 0, ORE.east(), 1), "a different manual target is unaffected");
        check(tracker.harvest(ALICE, 0, ORE, 1), "matching server harvest confirms the drop source");
        check(ALICE.equals(tracker.owner(0, ORE, 1)), "negative-height drops belong to the mining player");
        check(tracker.owner(0, ORE.east(), 1) == null && tracker.owner(-1, ORE, 1) == null,
                "unrelated positions and dimensions are untouched");
        check(tracker.owner(0, ORE, 2) == null, "later unrelated drops at this position are untouched");
        tracker.target(ALICE, 0, ORE.east(), 2);
        check(!tracker.harvest(ALICE, 0, ORE, 2), "changing the target unmarks the old one");
    }

    private static void cancellationAndExpiry() {
        AutoMiningDropTracker tracker = new AutoMiningDropTracker();
        tracker.target(ALICE, 0, ORE, 10);
        tracker.harvest(ALICE, 0, ORE, 10);
        tracker.target(ALICE, 0, null, 11);
        check(!tracker.harvest(ALICE, 0, ORE, 11), "manual handoff clears the automatic target");
        check(tracker.claimChain(ALICE, 0, ORE, 12), "a delayed chain reply survives target cancellation");
        check(!tracker.claimChain(ALICE, 0, ORE, 12), "a later manual chain cannot reuse the same origin claim");
        tracker.target(ALICE, 0, ORE, 20);
        check(!tracker.harvest(ALICE, 0, ORE, 21 + AutoMiningDropTracker.TARGET_TIMEOUT),
                "a disconnected client cannot leave a permanent target");
        tracker.target(ALICE, 0, ORE, 100);
        tracker.harvest(ALICE, 0, ORE, 100);
        tracker.advance(101);
        check(!tracker.hasDrops(), "the per-tick source map is cleared");
        check(!tracker.claimChain(ALICE, 0, ORE, 101 + AutoMiningDropTracker.CHAIN_TIMEOUT),
                "old automatic chain origins expire");
    }

    private static void cleanupAndBound() {
        AutoMiningDropTracker tracker = new AutoMiningDropTracker();
        for (int i = 0; i <= AutoMiningDropTracker.MAX_ROOTS; i++) {
            BlockPos pos = ORE.add(i, 0, 0);
            tracker.target(ALICE, 0, pos, 1);
            tracker.harvest(ALICE, 0, pos, 1);
        }
        check(!tracker.claimChain(ALICE, 0, ORE, 2), "recent chain history has a fixed upper bound");
        check(tracker.claimChain(ALICE, 0, ORE.east(), 2), "newer chain roots remain available");
        tracker.target(BOB, 1, ORE, 2);
        tracker.harvest(BOB, 1, ORE, 2);
        tracker.forgetDimension(0);
        check(tracker.owner(0, ORE, 1) == null && !tracker.harvest(ALICE, 0, ORE.add(64, 0, 0), 2),
                "world unload removes old targets and drop claims");
        check(BOB.equals(tracker.owner(1, ORE, 2)), "unloading one dimension leaves other dimensions alone");
        tracker.forget(BOB);
        check(tracker.owner(1, ORE, 2) == null && !tracker.claimChain(BOB, 1, ORE, 3),
                "logout/dimension change removes all of that player's claims");
    }

    private static void packetRoundTrip() {
        for (BlockPos pos : new BlockPos[]{ORE, new BlockPos(-100, -4096, 100), null}) {
            ByteBuf wire = Unpooled.buffer();
            ByteBuf roundTrip = Unpooled.buffer();
            try {
                new AutoMiningDrops.TargetMessage(-3, pos).toBytes(wire);
                AutoMiningDrops.TargetMessage received = new AutoMiningDrops.TargetMessage();
                received.fromBytes(wire.duplicate());
                received.toBytes(roundTrip);
                check(wire.equals(roundTrip), "target and cancel packets preserve all coordinate bits");
            } finally {
                wire.release();
                roundTrip.release();
            }
        }
    }

    private static void relocation() {
        ItemStack stack = new ItemStack(Items.DIAMOND, 17);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("preserve", "fortune/scorching/custom data");
        stack.setTagCompound(tag);
        EntityItem item = new EntityItem(null, 17.5, -39.5, -2.5, stack);
        item.setPickupDelay(30);
        item.setOwner("Alice");
        item.setThrower("original");
        NBTTagCompound before = item.writeToNBT(new NBTTagCompound());
        AutoMiningDrops.relocateItem(item, null, 32.25, -48, -16.75);
        NBTTagCompound after = item.writeToNBT(new NBTTagCompound());
        check(item.posX == 32.25 && item.posY == -47.9 && item.posZ == -16.75,
                "items appear just above the player's feet, even across chunk boundaries and below zero");
        check(item.getItem() == stack && item.getItem().getCount() == 17 && tag.equals(item.getItem().getTagCompound()),
                "the original stack, count and NBT are retained, not re-created or re-rolled");
        for (String key : new String[]{"Age", "PickupDelay", "Owner", "Thrower"}) {
            check(before.getTag(key).equals(after.getTag(key)), "drop metadata retained: " + key);
        }
        check(item.motionX == 0 && item.motionY == 0 && item.motionZ == 0, "drops do not fly back away");
        EntityXPOrb xp = new EntityXPOrb(null);
        xp.setPosition(1, 2, 3);
        AutoMiningDrops.relocateItem(xp, null, 32, 64, 16);
        check(xp.posX == 1 && xp.posY == 2 && xp.posZ == 3, "experience orbs are not relocated");
    }

    private static void randomSpawnOffsets() {
        BlockPos[] origins = {ORE, BlockPos.ORIGIN, new BlockPos(-1, -1, -1),
                new BlockPos(-16, -64, 15), new BlockPos(15, 64, -16), new BlockPos(-32, -4096, 31)};
        double[] offsets = {0.25D, 0.499D, 0.5D, 0.749D};
        int oldMisses = 0;
        int checked = 0;
        for (BlockPos origin : origins) {
            AutoMiningDropTracker tracker = new AutoMiningDropTracker();
            tracker.target(ALICE, 0, origin, 1);
            check(tracker.harvest(ALICE, 0, origin, 1), "the regression source is a confirmed auto harvest");
            EntityItem item = new EntityItem(null, 0, 0, 0, new ItemStack(Items.DIAMOND));
            for (double dx : offsets) for (double dy : offsets) for (double dz : offsets) {
                item.setPosition(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                if (tracker.owner(0, item.getPosition(), 1) == null) oldMisses++;
                check(ALICE.equals(tracker.owner(0, item.posX, item.posY, item.posZ, 1)),
                        "all vanilla random drop offsets must resolve to the mined block: " + origin + ", Y offset " + dy);
                check(tracker.owner(-1, item.posX, item.posY, item.posZ, 1) == null,
                        "using real spawn coordinates must not mix dimensions");
                check(tracker.owner(0, item.posX + 1, item.posY, item.posZ, 1) == null,
                        "do not replace exact attribution with a search of neighbouring blocks");
                checked++;
            }
        }
        check(oldMisses * 2 == checked, "reproduce the old +0.5 Y bug missing half of the sampled drops");
        System.out.println("Drop-coordinate regression: " + checked + " actual EntityItem spawn positions passed; "
                + "the old Entity.getPosition() lookup misses " + oldMisses + " of them.");
    }

    private static void verifyRelease(String releasePath, String orePath) throws Exception {
        try (JarFile release = new JarFile(releasePath)) {
            check(release.getManifest().getMainAttributes().getValue("MixinConfigs")
                    .contains("mixins.arcane_core.auto_drops.json"), "vanilla World hook is loaded early");
            JsonObject config = json(release, "mixins.arcane_core.auto_drops.json");
            check(config.getAsJsonArray("mixins").get(0).getAsString().equals("AutoMiningItemSpawnMixin"),
                    "drop routing runs on dedicated and integrated servers, not only the client");
            ClassNode hook = read(release, "com/arcanecore/mixin/AutoMiningItemSpawnMixin.class");
            boolean srg = false;
            for (MethodNode method : hook.methods) {
                if (method.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    if (!annotation.desc.endsWith("/Inject;")) continue;
                    srg |= ((List<?>) value(annotation, "method"))
                            .contains("func_72838_d(Lnet/minecraft/entity/Entity;)Z");
                    check(value((AnnotationNode) ((List<?>) value(annotation, "at")).get(0), "value").equals("HEAD"),
                            "move items before World selects their spawn chunk");
                }
            }
            check(srg, "the released vanilla hook includes the actual production SRG name");
            verifyVanillaServerSpawn();
            ClassNode routing = read(release, "com/arcanecore/compat/xray/AutoMiningDrops.class");
            boolean rawCoordinates = false;
            for (MethodNode method : routing.methods) {
                if (!method.name.equals("routeItem")) continue;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    check(!call.name.equals("getPosition") && !call.name.equals("func_180425_c"),
                            "the release must not use Entity's Y-shifting block position getter for drops");
                    rawCoordinates |= call.owner.equals("com/arcanecore/compat/xray/AutoMiningDropTracker")
                            && call.name.equals("owner") && call.desc.equals("(IDDDJ)Ljava/util/UUID;");
                }
            }
            check(rawCoordinates, "the actual release routes drops using their raw X/Y/Z coordinates");
            ClassNode client = read(release, "com/arcanecore/client/XRayAutoMining$MiningAccess.class");
            boolean markerBeforeDig = false;
            boolean markerSeen = false;
            for (MethodNode method : client.methods) {
                if (!method.name.equals("damage")) continue;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    // Java 8 emits a synthetic accessor to the outer class's private trackDrops().
                    if (call.owner.equals("com/arcanecore/client/XRayAutoMining")) markerSeen = true;
                    if (call.owner.equals("net/minecraft/client/multiplayer/PlayerControllerMP")
                            && call.name.equals("func_180512_c")) markerBeforeDig = markerSeen;
                }
            }
            check(markerBeforeDig, "the marker is sent before the vanilla digging packets, even for instant breaks");
            String chainName = "com/arcanecore/mixin/OreExcavationAutoDropsMixin.class";
            ClassNode chain = read(release, chainName);
            check(json(release, "mixins.arcane_core.oreexcavation.json").getAsJsonArray("mixins").toString()
                    .contains("OreExcavationAutoDropsMixin"), "chain hook is gated with the Ore Excavation integration");
            if (orePath != null) {
                try (JarFile ore = new JarFile(orePath)) {
                    ClassNode agent = read(ore, "oreexcavation/handlers/MiningAgent.class");
                    for (MethodNode method : chain.methods) {
                        if (method.visibleAnnotations == null) continue;
                        for (AnnotationNode annotation : method.visibleAnnotations) {
                            if (annotation.desc.endsWith("/Inject;")) {
                                for (Object selector : (List<?>) value(annotation, "method")) {
                                    check(agent.methods.stream().anyMatch(m -> (m.name + m.desc).equals(selector)),
                                            "actual Ore Excavation constructor matches the injection");
                                }
                            }
                            if (!annotation.desc.endsWith("/ModifyArg;")) continue;
                            AnnotationNode at = (AnnotationNode) value(annotation, "at");
                            String target = (String) value(at, "target");
                            int matches = 0;
                            for (MethodNode candidate : agent.methods) {
                                if (!candidate.name.equals("dropEverything")) continue;
                                for (AbstractInsnNode instruction : candidate.instructions.toArray()) {
                                    if (!(instruction instanceof MethodInsnNode)) continue;
                                    MethodInsnNode call = (MethodInsnNode) instruction;
                                    if (target.equals("L" + call.owner + ";" + call.name + call.desc)) matches++;
                                }
                            }
                            check(matches == 3 && value(annotation, "require").equals(matches),
                                    "all three production spawn callsites match; item-only routing leaves XP alone");
                        }
                    }
                }
            }
        }
    }

    private static void verifyVanillaServerSpawn() throws Exception {
        try (InputStream stream = AutoMiningDropsSmokeTest.class.getClassLoader()
                .getResourceAsStream("net/minecraft/world/WorldServer.class")) {
            ClassNode serverWorld = new ClassNode();
            new ClassReader(stream).accept(serverWorld, 0);
            boolean delegatesToWorld = false;
            for (MethodNode method : serverWorld.methods) {
                if (!method.desc.equals("(Lnet/minecraft/entity/Entity;)Z")) continue;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    delegatesToWorld |= call.owner.equals("net/minecraft/world/World")
                            && (call.name.equals("spawnEntity") || call.name.equals("func_72838_d"));
                }
            }
            check(delegatesToWorld, "the actual Forge WorldServer spawn path reaches the early World hook");
        }
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (InputStream stream = jar.getInputStream(jar.getJarEntry(name))) {
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, 0);
            return node;
        }
    }

    private static JsonObject json(JarFile jar, String name) throws Exception {
        try (InputStream stream = jar.getInputStream(jar.getJarEntry(name))) {
            return new JsonParser().parse(new InputStreamReader(stream, "UTF-8")).getAsJsonObject();
        }
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation value: " + key);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
