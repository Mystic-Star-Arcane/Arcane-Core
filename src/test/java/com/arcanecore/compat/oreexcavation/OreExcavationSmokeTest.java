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
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;

/** Checks ore search and injection call sites without starting a Minecraft client or server. */
public final class OreExcavationSmokeTest {
    private static final BlockPos ORIGIN = new BlockPos(100, -16, 100);

    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        OreDictionary.registerOre("oreIron", Blocks.IRON_ORE);
        Agent ore = agent(Blocks.IRON_ORE.getDefaultState());
        Set<BlockPos> initial = neighbourhood(ore, ORIGIN);
        check(initial.size() == 343, "all 7x7x7 positions, not just adjacent blocks, are searched");
        for (BlockPos offset : new BlockPos[]{new BlockPos(3, 0, 0), new BlockPos(-3, 0, 0),
                new BlockPos(0, 3, 0), new BlockPos(0, 0, -3), new BlockPos(3, 3, 3)}) {
            check(initial.contains(ORIGIN.add(offset)), "ore across an air gap is searched: " + offset);
        }
        Map<BlockPos, IBlockState> world = new HashMap<>();
        for (int x : new int[]{0, 3, 6, 9, 13}) world.put(ORIGIN.add(x, 0, 0), Blocks.IRON_ORE.getDefaultState());
        world.put(ORIGIN.add(9, 1, 0), Blocks.DIAMOND_ORE.getDefaultState());
        Set<BlockPos> harvested = harvest(ore, world);
        check(harvested.size() == 4, "recursive search follows ore at offsets 0, 3, 6 and 9");
        check(harvested.contains(ORIGIN.add(9, 0, 0)), "recursive ore search goes beyond the initial 7x7x7 box");
        check(!harvested.contains(ORIGIN.add(13, 0, 0)), "a four-block jump cannot bridge a larger gap");
        check(!harvested.contains(ORIGIN.add(9, 1, 0)), "recursion does not harvest another ore type");
        check(matches(ore, Blocks.IRON_ORE.getDefaultState()), "same ore matches");
        check(!matches(ore, Blocks.DIAMOND_ORE.getDefaultState()), "other ores do not match");
        check(!matches(ore, Blocks.AIR.getDefaultState()), "air gaps are not harvested");
        OreExcavationShapeInvoker rejectingShape = (origin, pos, facing) -> false;
        check(shapeAllowed(ore, rejectingShape), "ore neighbourhood is not clipped by a shape template");

        Agent stone = agent(Blocks.STONE.getDefaultState());
        check(neighbourhood(stone, ORIGIN).size() == 27, "non-ore search keeps the original 3x3x3 neighbourhood");
        check(!shapeAllowed(stone, rejectingShape), "non-ore shape rules remain intact");
        OreExcavationBlockGroupsInvoker acceptingGroup = (group, candidate) -> true;
        check((Boolean) invoke(stone, "arcaneCore$matchEquivalentOres",
                new Class<?>[]{Object.class, List.class, IBlockState.class}, acceptingGroup,
                Collections.emptyList(), Blocks.STONE.getDefaultState()), "original block-group matches are preserved");

        if (args.length > 0) {
            verifyRedirectTargets(args[0], null);
            if (args.length > 1) verifyRedirectTargets(args[0], args[1]);
        }
        System.out.println("Ore Excavation smoke test passed: recursive gap search beyond the start box, matching and original non-ore rules.");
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
            int searchLoops = 0;
            for (MethodNode handler : mixin.methods) {
                if (handler.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : handler.visibleAnnotations) {
                    if ("Lorg/spongepowered/asm/mixin/injection/ModifyConstant;".equals(annotation.desc)) {
                        verifySearchLoopTargets(agent, annotation);
                        searchLoops++;
                    }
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
            check(searchLoops == 1, "recursive search-loop constant modifier was checked");
            System.out.println("Actual Ore Excavation JAR: both redirects and all 12 search-loop bounds verified for "
                    + (mixinPath == null ? "compiled mixin" : mixinPath) + ".");
        }
    }

    private static void verifySearchLoopTargets(ClassNode agent, AnnotationNode annotation) {
        List<?> slices = (List<?>) value(annotation, "slice");
        check(slices.size() == 1, "one shared search-loop slice");
        AnnotationNode slice = (AnnotationNode) slices.get(0);
        AnnotationNode from = (AnnotationNode) value(slice, "from");
        AnnotationNode to = (AnnotationNode) value(slice, "to");
        check("CONSTANT".equals(value(from, "value"))
                && ((List<?>) value(from, "args")).contains("intValue=-1")
                && Integer.valueOf(0).equals(value(from, "ordinal")), "search slice starts at the first loop lower bound");
        String endTarget = (String) value(to, "target");
        int methods = 0;
        for (Object selector : (List<?>) value(annotation, "method")) {
            for (MethodNode method : agent.methods) {
                if (!(method.name + method.desc).equals(selector)) continue;
                boolean inside = false;
                boolean foundEnd = false;
                int lower = 0;
                int upper = 0;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() == Opcodes.ICONST_M1) inside = true;
                    if (!inside) continue;
                    if (instruction.getOpcode() == Opcodes.ICONST_M1) lower++;
                    if (instruction.getOpcode() == Opcodes.ICONST_1) upper++;
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (!("L" + call.owner + ";" + call.name + call.desc).equals(endTarget)) continue;
                    foundEnd = true;
                    break;
                }
                check(foundEnd && lower == 3 && upper == 3,
                        "exactly three lower and upper bounds in " + selector + ", without touching booleans");
                methods++;
            }
        }
        check(methods == 2, "both initial and recursive native loops are expanded");
        check(Integer.valueOf(12).equals(value(annotation, "require"))
                && Integer.valueOf(12).equals(value(annotation, "allow")), "all 12 bounds must match exactly");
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
        invoke(agent, "arcaneCore$detectOre", new Class<?>[]{CallbackInfo.class}, callback());
        return agent;
    }

    private static Set<BlockPos> neighbourhood(Agent agent, BlockPos centre) throws Exception {
        int min = (Integer) invoke(agent, "arcaneCore$oreNeighbourhoodBound", new Class<?>[]{int.class}, -1);
        int max = (Integer) invoke(agent, "arcaneCore$oreNeighbourhoodBound", new Class<?>[]{int.class}, 1);
        Set<BlockPos> positions = new HashSet<>();
        for (int x = min; x <= max; x++) {
            for (int y = min; y <= max; y++) {
                for (int z = min; z <= max; z++) positions.add(centre.add(x, y, z));
            }
        }
        return positions;
    }

    private static Set<BlockPos> harvest(Agent agent, Map<BlockPos, IBlockState> world) throws Exception {
        ArrayDeque<BlockPos> scheduled = new ArrayDeque<>(neighbourhood(agent, ORIGIN));
        Set<BlockPos> checked = new HashSet<>();
        Set<BlockPos> harvested = new HashSet<>();
        while (!scheduled.isEmpty()) {
            BlockPos pos = scheduled.remove();
            if (!checked.add(pos) || !world.containsKey(pos) || !matches(agent, world.get(pos))) continue;
            harvested.add(pos);
            scheduled.addAll(neighbourhood(agent, pos));
        }
        return harvested;
    }

    private static boolean matches(Agent agent, IBlockState state) throws Exception {
        return (Boolean) invoke(agent, "arcaneCore$hasMatchingOreDictionaryId", new Class<?>[]{IBlockState.class}, state);
    }

    private static boolean shapeAllowed(Agent agent, Object shape) throws Exception {
        return (Boolean) invoke(agent, "arcaneCore$ignoreShapeForOreSearch",
                new Class<?>[]{Object.class, BlockPos.class, BlockPos.class, EnumFacing.class},
                shape, ORIGIN, ORIGIN.add(3, 0, 0), EnumFacing.NORTH);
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
    }
}
