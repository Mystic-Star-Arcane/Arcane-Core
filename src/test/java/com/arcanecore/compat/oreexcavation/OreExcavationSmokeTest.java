package com.arcanecore.compat.oreexcavation;

import com.arcanecore.mixin.OreExcavationBlockGroupsInvoker;
import com.arcanecore.mixin.OreExcavationMiningAgentMixin;
import com.arcanecore.mixin.OreExcavationShapeInvoker;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.oredict.OreDictionary;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarFile;

/** Checks ore search and injection call sites without starting a Minecraft client or server. */
public final class OreExcavationSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        OreDictionary.registerOre("oreIron", Blocks.IRON_ORE);
        Agent ore = agent(Blocks.IRON_ORE.getDefaultState());
        invoke(ore, "arcaneCore$queueOreSearchArea", new Class<?>[]{CallbackInfo.class}, callback());
        check(ore.queued.size() == 343, "all 7x7x7 positions, not just adjacent blocks, are queued");
        for (BlockPos offset : new BlockPos[]{new BlockPos(3, 0, 0), new BlockPos(-3, 0, 0),
                new BlockPos(0, 3, 0), new BlockPos(0, 0, -3), new BlockPos(3, 3, 3)}) {
            check(ore.queued.contains(ore.origin.add(offset)), "ore across an air gap is searched: " + offset);
        }
        check(!rejected(ore, ore.origin.add(3, -3, 3)), "radius-three boundary remains included");
        check(rejected(ore, ore.origin.add(4, 0, 0)), "recursive search cannot escape the fixed box");
        check(!rejected(ore, null), "null append requests still reach the original null guard");
        check(matches(ore, Blocks.IRON_ORE.getDefaultState()), "same ore matches");
        check(!matches(ore, Blocks.DIAMOND_ORE.getDefaultState()), "other ores do not match");
        check(!matches(ore, Blocks.AIR.getDefaultState()), "air gaps are not harvested");
        OreExcavationShapeInvoker rejectingShape = (origin, pos, facing) -> false;
        check(shapeAllowed(ore, rejectingShape), "ore box is not clipped by a shape template");

        Agent stone = agent(Blocks.STONE.getDefaultState());
        invoke(stone, "arcaneCore$queueOreSearchArea", new Class<?>[]{CallbackInfo.class}, callback());
        check(stone.queued.isEmpty(), "non-ore initialization does not add extra candidates");
        check(!rejected(stone, stone.origin.add(20, 0, 0)), "non-ore original chain range is unchanged");
        check(!shapeAllowed(stone, rejectingShape), "non-ore shape rules remain intact");
        OreExcavationBlockGroupsInvoker acceptingGroup = (group, candidate) -> true;
        check((Boolean) invoke(stone, "arcaneCore$matchEquivalentOres",
                new Class<?>[]{Object.class, List.class, IBlockState.class}, acceptingGroup,
                Collections.emptyList(), Blocks.STONE.getDefaultState()), "original block-group matches are preserved");

        if (args.length > 0) {
            verifyRedirectTargets(args[0], null);
            if (args.length > 1) verifyRedirectTargets(args[0], args[1]);
        }
        System.out.println("Ore Excavation smoke test passed: gap search, bounds, matching and original non-ore rules.");
    }

    private static void verifyRedirectTargets(String modPath, String mixinPath) throws Exception {
        try (JarFile mod = new JarFile(modPath);
             JarFile mixins = mixinPath == null ? null : new JarFile(mixinPath)) {
            String mixinEntry = "com/arcanecore/mixin/OreExcavationMiningAgentMixin.class";
            ClassNode mixin;
            try (InputStream stream = mixins == null
                    ? OreExcavationSmokeTest.class.getResourceAsStream("/" + mixinEntry)
                    : mixins.getInputStream(mixins.getJarEntry(mixinEntry))) {
                mixin = read(stream);
            }
            ClassNode agent;
            try (InputStream stream = mod.getInputStream(mod.getJarEntry("oreexcavation/handlers/MiningAgent.class"))) {
                agent = read(stream);
            }
            int verified = 0;
            for (MethodNode handler : mixin.methods) {
                if (handler.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : handler.visibleAnnotations) {
                    if (!"Lorg/spongepowered/asm/mixin/injection/Redirect;".equals(annotation.desc)) continue;
                    AnnotationNode at = (AnnotationNode) value(annotation, "at");
                    String target = (String) value(at, "target");
                    int matches = 0;
                    for (Object selector : (List<?>) value(annotation, "method")) {
                        for (MethodNode method : agent.methods) {
                            if (!(method.name + method.desc).equals(selector)) continue;
                            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                                if (!(instruction instanceof MethodInsnNode)) continue;
                                MethodInsnNode call = (MethodInsnNode) instruction;
                                if (("L" + call.owner + ";" + call.name + call.desc).equals(target)) matches++;
                            }
                        }
                    }
                    check(matches == 1, "actual Ore Excavation JAR must contain one target for "
                            + handler.name + ": " + target + " (found " + matches + ")");
                    verified++;
                }
            }
            check(verified == 2, "both redirect annotations were checked");
            System.out.println("Actual Ore Excavation JAR: both redirects verified for "
                    + (mixinPath == null ? "compiled mixin" : mixinPath) + ".");
        }
    }

    private static ClassNode read(InputStream stream) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(stream).accept(node, 0);
        return node;
    }

    private static Object value(AnnotationNode annotation, String name) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (name.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation field: " + name);
    }

    private static Agent agent(IBlockState state) throws Exception {
        Agent agent = new Agent();
        agent.state = state;
        agent.origin = new BlockPos(100, -16, 100);
        invoke(agent, "arcaneCore$detectOre", new Class<?>[]{CallbackInfo.class}, callback());
        return agent;
    }

    private static boolean rejected(Agent agent, BlockPos pos) throws Exception {
        CallbackInfo info = callback();
        invoke(agent, "arcaneCore$keepOreSearchInsideBox",
                new Class<?>[]{BlockPos.class, CallbackInfo.class}, pos, info);
        return info.isCancelled();
    }

    private static boolean matches(Agent agent, IBlockState state) throws Exception {
        return (Boolean) invoke(agent, "arcaneCore$hasMatchingOreDictionaryId", new Class<?>[]{IBlockState.class}, state);
    }

    private static boolean shapeAllowed(Agent agent, Object shape) throws Exception {
        return (Boolean) invoke(agent, "arcaneCore$ignoreShapeForOreSearch",
                new Class<?>[]{Object.class, BlockPos.class, BlockPos.class, EnumFacing.class},
                shape, agent.origin, agent.origin.add(3, 0, 0), EnumFacing.NORTH);
    }

    private static Object invoke(Agent agent, String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = OreExcavationMiningAgentMixin.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(agent, arguments);
    }

    private static CallbackInfo callback() {
        return new CallbackInfo("oreExcavationSmokeTest", true);
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static final class Agent extends OreExcavationMiningAgentMixin {
        private final Set<BlockPos> queued = new HashSet<>();

        @Override
        public void appendBlock(BlockPos pos) {
            queued.add(pos);
        }
    }
}
