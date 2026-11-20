import com.arcanecore.compat.height.WorldHeightCompat;
import com.arcanecore.mixin.BotaniaMushroomHeightMixin;
import com.arcanecore.mixin.BotaniaMushroomWorldgenMixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.state.IBlockState;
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
import java.util.jar.JarFile;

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
        if (args[5].equals("ffd")) checkLegacyScope();
        System.out.println("PASS: Botania mushroom hooks, bounds " + min + ".." + max + " and ordinary "
                + ordinaryMin + ".." + ordinaryMax + "; provider=" + args[5]);
    }

    private static void checkWorld(World world, int min, int max) throws Exception {
        DecorateBiomeEvent.Decorate event = new DecorateBiomeEvent.Decorate(world);
        int range = sample("arcaneCore$mushroomHeightRange", 26, event);
        int origin = sample("arcaneCore$mushroomHeightOrigin", 4, event);
        check(origin == Math.min(0, min) + 4 && origin + range - 1 == 29, "generation interval");
        check(range > 0 && origin >= min, "invalid generation bounds");
        BotaniaMushroomHeightMixin mushroom = new BotaniaMushroomHeightMixin() { };
        int lower = survival("arcaneCore$mushroomMinY", 0, mushroom, world);
        int upper = survival("arcaneCore$mushroomMaxY", 256, mushroom, world);
        check(lower == min && upper == max, "survival bounds");
        for (int y : new int[] {min - 1, min, -1, 0, 29, 255, max - 1, max}) {
            check((y >= lower && y < upper) == (y >= min && y < max), "survival edge at " + y);
        }
        for (int offset = 0; offset < range; offset++) {
            check(origin + offset >= lower && origin + offset < upper, "sample fails survival height check");
        }
    }

    private static void checkLegacyScope() throws Exception {
        Class<?> hooks = Class.forName("xy177.farmersfuturedelight.core.FFDHeightHooks");
        World world = new World(true);
        DecorateBiomeEvent.Decorate event = new DecorateBiomeEvent.Decorate(world);
        Method wrap = BotaniaMushroomWorldgenMixin.class.getDeclaredMethod("arcaneCore$extendedDecoration",
                DecorateBiomeEvent.Decorate.class, Operation.class);
        wrap.setAccessible(true);
        try (AutoCloseable ignored = (AutoCloseable) hooks.getMethod("enterLegacyWorldgenHeight").invoke(null)) {
            check(WorldHeightCompat.minY(world) == 0, "test must start inside legacy decoration");
            Operation<Void> generate = arguments -> {
                check(arguments.length == 1 && arguments[0] == event, "original event forwarding");
                check(WorldHeightCompat.minY(world) == -64, "FFD still masks negative blocks");
                return null;
            };
            wrap.invoke(null, event, generate);
            check(WorldHeightCompat.minY(world) == 0, "normal path leaked extended height");
            RuntimeException expected = new RuntimeException("decoration failure");
            try {
                wrap.invoke(null, event, (Operation<Void>) arguments -> { throw expected; });
                throw new AssertionError("original failure was swallowed");
            } catch (InvocationTargetException error) {
                check(error.getCause() == expected, "original failure was changed");
            }
            check(WorldHeightCompat.minY(world) == 0, "failure path leaked extended height");
        }
        check(WorldHeightCompat.minY(world) == -64, "outer height scope was not restored");
        System.out.println("PASS: FFD legacy scope opens negative heights and restores state on success/failure");
    }

    private static int sample(String name, int original, DecorateBiomeEvent.Decorate event) throws Exception {
        Method method = BotaniaMushroomWorldgenMixin.class.getDeclaredMethod(name, int.class, DecorateBiomeEvent.Decorate.class);
        method.setAccessible(true);
        return (Integer) method.invoke(null, original, event);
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
}
