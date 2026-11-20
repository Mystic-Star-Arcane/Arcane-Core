import com.arcanecore.compat.height.WorldHeightCompat;
import com.arcanecore.compat.thaumcraft.UndergroundCrystals;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import thaumcraft.common.config.ModConfig;
import thaumcraft.common.lib.utils.BlockUtils;
import thaumcraft.common.world.biomes.BiomeHandler;

/** Executes compiled generation code with in-memory caves; inspects the installed native branch. */
public final class UndergroundCrystalsSmoke {
    public static void main(String[] args) throws Exception {
        verifyTarget(args[0]);
        int min = Integer.parseInt(args[1]);
        String provider = args[2];
        check(WorldHeightCompat.minY(new World(true)) == min, "height backend");
        checkCaves(min);
        checkRejectedWorlds();
        if (provider.equals("ffd")) checkFfdScope();
        System.out.println("PASS: negative crystal generation, provider=" + provider + ", min=" + min);
    }

    private static void checkCaves(int min) {
        Set<String> elements = new HashSet<>();
        for (String floor : new String[] {"farmers_future_delight:deepslate", "farmers_future_delight:tuff"}) {
            World world = new World(true);
            world.rock = new Block(floor, Material.ROCK, true, false);
            for (int cx = -4; cx < 4; cx++) {
                for (int cz = -4; cz < 4; cz++) UndergroundCrystals.generate(world, cx, cz);
            }
            if (min >= 0) {
                check(world.placed.isEmpty() && world.reads == 0, "ordinary world must not generate extra crystals");
                continue;
            }
            check(!world.placed.isEmpty(), "no crystals on " + floor);
            for (Map.Entry<BlockPos, IBlockState> entry : world.placed.entrySet()) {
                BlockPos pos = entry.getKey();
                check(pos.getY() >= min && pos.getY() < 0, "placement escaped negative layers");
                check((pos.getX() & 15) >= 1 && (pos.getX() & 15) <= 15
                        && (pos.getZ() & 15) >= 1 && (pos.getZ() & 15) <= 15, "cluster escaped generating chunk");
                check(BlockUtils.isBlockTouching(world, pos, Material.ROCK, true), "unsupported crystal");
                elements.add(entry.getValue().getBlock().id);
            }
            World repeat = new World(true);
            repeat.rock = world.rock;
            World first = new World(true);
            first.rock = world.rock;
            UndergroundCrystals.generate(first, 1, -2);
            UndergroundCrystals.generate(repeat, 1, -2);
            check(first.placed.keySet().equals(repeat.placed.keySet()), "same seed/chunk is not deterministic");
        }
        if (min < 0) {
            check(elements.size() == 6, "not all native elements generated: " + elements);
            check(BiomeHandler.selections > 0, "biome aspect selection was lost");
        }
    }

    private static void checkRejectedWorlds() {
        World world = new World(true);
        world.isRemote = true;
        UndergroundCrystals.generate(world, 0, 0);
        check(world.reads == 0 && world.placed.isEmpty(), "generated on client");
        world.isRemote = false;
        ModConfig.CONFIG_WORLD.oreDensity = 0;
        UndergroundCrystals.generate(world, 0, 0);
        check(world.reads == 0 && world.placed.isEmpty(), "ignored zero density");
        ModConfig.CONFIG_WORLD.oreDensity = 100;
        world.solidWorld = true;
        UndergroundCrystals.generate(world, 0, 0);
        check(world.placed.isEmpty(), "replaced solid terrain");
        world.solidWorld = false;
        world.noSupport = true;
        UndergroundCrystals.generate(world, 0, 0);
        check(world.placed.isEmpty(), "generated in unsupported air");
        world.noSupport = false;
        world.filler = new Block("lava", Material.LAVA, false, true);
        UndergroundCrystals.generate(world, 0, 0);
        check(world.placed.isEmpty(), "replaced liquid");
        world.filler = new Block("air", Material.AIR, false, true);
        world.rock = new Block("partial_rock", Material.ROCK, false, false);
        UndergroundCrystals.generate(world, 0, 0);
        check(world.placed.isEmpty(), "ignored solid-face requirement");
    }

    private static void checkFfdScope() throws Exception {
        World world = new World(true);
        Class<?> hooks = Class.forName("xy177.farmersfuturedelight.core.FFDHeightHooks");
        try (AutoCloseable ignored = (AutoCloseable) hooks.getMethod("enterLegacyWorldgenHeight").invoke(null)) {
            check(WorldHeightCompat.minY(world) == 0, "legacy test precondition");
            for (int cx = 0; cx < 4; cx++) UndergroundCrystals.generate(world, cx, 0);
            check(!world.placed.isEmpty(), "legacy height scope suppressed negative crystals");
            check(WorldHeightCompat.minY(world) == 0, "success leaked extended height scope");
            RuntimeException failure = new RuntimeException("write failed");
            world.failure = failure;
            try {
                for (int cx = 4; cx < 12; cx++) UndergroundCrystals.generate(world, cx, 0);
                throw new AssertionError("no write failure observed");
            } catch (RuntimeException expected) {
                check(expected == failure, "write failure was changed");
            }
            check(WorldHeightCompat.minY(world) == 0, "failure leaked extended height scope");
        }
        check(WorldHeightCompat.minY(world) == -64, "outer height scope changed");
        World ordinary = new World(false);
        UndergroundCrystals.generate(ordinary, 0, 0);
        check(ordinary.placed.isEmpty() && ordinary.reads == 0, "FFD ordinary world changed");
    }

    private static void verifyTarget(String path) throws Exception {
        try (JarFile jar = new JarFile(path)) {
            ClassNode node = new ClassNode();
            new ClassReader(jar.getInputStream(jar.getJarEntry("thaumcraft/common/world/ThaumcraftWorldGenerator.class")))
                    .accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            MethodNode target = null;
            for (MethodNode method : node.methods) {
                if (method.name.equals("generateOres")
                        && method.desc.equals("(Lnet/minecraft/world/World;Ljava/util/Random;IIZ)V")) target = method;
            }
            check(target != null, "missing installed crystal generator target");
            boolean inSlice = false;
            boolean regenerationGuard = false;
            int conditionals = 0;
            int anchors = 0;
            for (AbstractInsnNode instruction : target.instructions) {
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (field.name.equals("generateCrystals")) inSlice = true;
                    if (inSlice && field.name.equals("regenCrystals")) regenerationGuard = true;
                }
                if (!inSlice) continue;
                if (instruction instanceof JumpInsnNode && instruction.getOpcode() != Opcodes.GOTO) conditionals++;
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (call.owner.equals("java/lang/Math") && call.name.equals("round") && call.desc.equals("(F)I")) {
                        anchors++;
                        check(regenerationGuard && conditionals >= 3, "anchor runs before generation/retrogen guards");
                        break;
                    }
                }
            }
            check(anchors == 1, "crystal-specific injection anchor missing");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
