import com.arcanecore.compat.height.WorldHeightCompat;
import com.arcanecore.botania.UndergroundMushrooms;
import com.arcanecore.mixin.BotaniaMushroomHeightMixin;
import com.arcanecore.mixin.BotaniaMushroomWorldgenMixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Random;
import java.util.jar.JarFile;
import vazkii.botania.common.core.handler.ConfigHandler;

/** Executes the built hooks and checks selectors against the installed Botania bytecode. */
public final class BotaniaMushroomSmoke {
    public static void main(String[] args) throws Exception {
        verifyTargets(args[0]);
        int min = Integer.parseInt(args[1]);
        int max = Integer.parseInt(args[2]);
        int ordinaryMin = Integer.parseInt(args[3]);
        int ordinaryMax = Integer.parseInt(args[4]);
        checkWorld(new World(true), min, max);
        checkWorld(new World(false), ordinaryMin, ordinaryMax);
        checkGeneration(new World(true), min);
        checkGeneration(new World(false), ordinaryMin);
        if (args[5].equals("ffd")) checkLegacyScope();
        System.out.println("PASS: Botania mushroom hooks, bounds " + min + ".." + max + " and ordinary "
                + ordinaryMin + ".." + ordinaryMax + "; provider=" + args[5]);
    }

    private static void checkWorld(World world, int min, int max) throws Exception {
        BotaniaMushroomHeightMixin mushroom = new BotaniaMushroomHeightMixin() { };
        int lower = survival("arcaneCore$mushroomMinY", 0, mushroom, world);
        int upper = survival("arcaneCore$mushroomMaxY", 256, mushroom, world);
        check(lower == min && upper == max, "survival bounds");
        for (int y : new int[] {min - 1, min, -1, 0, 29, 255, max - 1, max}) {
            check((y >= lower && y < upper) == (y >= min && y < max), "survival edge at " + y);
        }
    }

    private static void checkGeneration(World world, int min) throws Exception {
        DecorateBiomeEvent.Decorate event = new DecorateBiomeEvent.Decorate(world);
        event.result = DecorateBiomeEvent.Decorate.Result.DENY;
        int[] originalCalls = {0};
        Operation<Void> original = arguments -> {
            check(arguments.length == 1 && arguments[0] == event, "original event forwarding");
            check(event.getResult() == DecorateBiomeEvent.Decorate.Result.DENY, "surface denial was cleared");
            originalCalls[0]++;
            return null;
        };
        for (String floor : new String[] {"farmers_future_delight:deepslate", "farmers_future_delight:tuff"}) {
            world.floor = new Block(floor, true);
            world.placed.clear();
            CandidateRandom random = new CandidateRandom();
            event.random = random;
            wrap().invoke(null, event, original);
            if (min >= 0) {
                check(world.placed.isEmpty() && random.calls == 0, "ordinary world changed");
            } else {
                check(!world.placed.isEmpty(), "no negative mushrooms on " + floor + " when FLOWERS denied");
                check(random.calls == 4 * ConfigHandler.mushroomQuantity, "mushroom attempt budget changed");
                for (BlockPos placed : world.placed.keySet()) {
                    check(placed.getY() >= min + 4 && placed.getY() < 0, "negative pass changed positive layers");
                }
            }
        }
        check(originalCalls[0] == 2, "original decorator must run exactly once per event");
        if (min < 0) System.out.println("PASS: denied FLOWERS event places negative mushrooms on deepslate and tuff");
        world.placed.clear();
        event.type = DecorateBiomeEvent.Decorate.EventType.TREE;
        UndergroundMushrooms.generate(event);
        check(world.placed.isEmpty(), "extra pass for non-flower event");
        event.type = DecorateBiomeEvent.Decorate.EventType.FLOWERS;
        world.floor = new Block("test:partial_block", false);
        UndergroundMushrooms.generate(event);
        check(world.placed.isEmpty(), "unsupported substrate accepted");
        world.floor = new Block("farmers_future_delight:tuff", true);
        world.isRemote = true;
        UndergroundMushrooms.generate(event);
        check(world.placed.isEmpty(), "generated on client");
        world.isRemote = false;
        int quantity = ConfigHandler.mushroomQuantity;
        try {
            ConfigHandler.mushroomQuantity = 0;
            UndergroundMushrooms.generate(event);
            check(world.placed.isEmpty(), "disabled mushrooms still generated");
        } finally {
            ConfigHandler.mushroomQuantity = quantity;
        }
    }

    private static void checkLegacyScope() throws Exception {
        Class<?> hooks = Class.forName("xy177.farmersfuturedelight.core.FFDHeightHooks");
        World world = new World(true);
        DecorateBiomeEvent.Decorate event = new DecorateBiomeEvent.Decorate(world);
        Method wrap = wrap();
        event.random = new CandidateRandom();
        try (AutoCloseable ignored = (AutoCloseable) hooks.getMethod("enterLegacyWorldgenHeight").invoke(null)) {
            check(WorldHeightCompat.minY(world) == 0, "test must start inside legacy decoration");
            Operation<Void> generate = arguments -> {
                check(arguments.length == 1 && arguments[0] == event, "original event forwarding");
                check(WorldHeightCompat.minY(world) == 0, "surface decorator no longer uses caller's height scope");
                return null;
            };
            wrap.invoke(null, event, generate);
            check(!world.placed.isEmpty(), "FFD legacy scope still prevents negative mushrooms");
            check(WorldHeightCompat.minY(world) == 0, "normal path leaked extended height");
            RuntimeException expected = new RuntimeException("decoration failure");
            try {
                wrap.invoke(null, event, (Operation<Void>) arguments -> { throw expected; });
                throw new AssertionError("original failure was swallowed");
            } catch (InvocationTargetException error) {
                check(error.getCause() == expected, "original failure was changed");
            }
            check(WorldHeightCompat.minY(world) == 0, "failure path leaked extended height");
            world.placed.clear();
            world.placementFailure = expected;
            try {
                wrap.invoke(null, event, generate);
                throw new AssertionError("placement failure was swallowed");
            } catch (InvocationTargetException error) {
                check(error.getCause() == expected, "placement failure was changed");
            }
            check(WorldHeightCompat.minY(world) == 0, "placement failure leaked extended height");
        }
        check(WorldHeightCompat.minY(world) == -64, "outer height scope was not restored");
        System.out.println("PASS: FFD legacy scope opens negative heights and restores state on success/failure");
    }

    private static Method wrap() throws Exception {
        Method method = BotaniaMushroomWorldgenMixin.class.getDeclaredMethod("arcaneCore$extendedDecoration",
                DecorateBiomeEvent.Decorate.class, Operation.class);
        method.setAccessible(true);
        return method;
    }

    private static int survival(String name, int original, Object target, World world) throws Exception {
        Method method = BotaniaMushroomHeightMixin.class.getDeclaredMethod(name, int.class,
                World.class, BlockPos.class, IBlockState.class);
        method.setAccessible(true);
        return (Integer) method.invoke(target, original, world, null, null);
    }

    private static void verifyTargets(String path) throws Exception {
        try (JarFile jar = new JarFile(path)) {
            MethodNode decorate = method(jar, "vazkii/botania/common/core/handler/BiomeDecorationHandler.class",
                    "onWorldDecoration", "(Lnet/minecraftforge/event/terraingen/DecorateBiomeEvent$Decorate;)V");
            int range = 0;
            int offset = 0;
            boolean mushroom = false;
            for (AbstractInsnNode instruction : decorate.instructions) {
                if (instruction instanceof IntInsnNode && ((IntInsnNode) instruction).operand == 26) {
                    range++;
                    mushroom = true;
                }
                if (mushroom && instruction.getOpcode() == Opcodes.ICONST_4) offset++;
            }
            check(range == 1 && offset == 1, "mushroom-only height selectors no longer match");
            MethodNode stay = method(jar, "vazkii/botania/common/block/decor/BlockModMushroom.class",
                    "func_180671_f", "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z");
            int lower = 0;
            int upper = 0;
            for (AbstractInsnNode instruction : stay.instructions) {
                if (instruction.getOpcode() == Opcodes.IFLT) lower++;
                if (instruction instanceof IntInsnNode && ((IntInsnNode) instruction).operand == 256) upper++;
            }
            check(lower == 1 && upper == 1, "survival height selectors no longer match");
        }
    }

    private static MethodNode method(JarFile jar, String name, String method, String descriptor) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(jar.getInputStream(jar.getJarEntry(name)))
                .accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        for (MethodNode candidate : node.methods) {
            if (candidate.name.equals(method) && candidate.desc.equals(descriptor)) return candidate;
        }
        throw new AssertionError("Missing Botania target: " + name + ":" + method + descriptor);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class CandidateRandom extends Random {
        int calls;
        public int nextInt(int bound) {
            calls++;
            // Present a cave floor at Y=-40 so successful placement is deterministic.
            return bound > 16 ? bound - 39 : calls % bound;
        }
    }
}
