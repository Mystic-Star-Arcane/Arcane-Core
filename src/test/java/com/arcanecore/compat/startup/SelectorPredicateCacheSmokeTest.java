package com.arcanecore.compat.startup;

import com.arcanecore.mixin.SelectorPredicateCacheMixin;
import com.google.common.base.Predicate;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.multipart.ConditionPropertyValue;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.JarFile;

/** Checks compilation reuse, state evaluation and release selectors without launching Minecraft. */
public final class SelectorPredicateCacheSmokeTest {
    private static final Method LOOKUP;

    static {
        try {
            LOOKUP = SelectorPredicateCacheMixin.class.getDeclaredMethod(
                    "arcaneCore$reusePredicate", BlockStateContainer.class, Operation.class);
            LOOKUP.setAccessible(true);
        } catch (Exception failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        BlockStateContainer container = Blocks.STONE.getBlockState();
        AtomicInteger compilations = new AtomicInteger();
        ConditionPropertyValue condition = new ConditionPropertyValue("variant", "granite");
        Operation<Predicate<IBlockState>> original = values -> {
            compilations.incrementAndGet();
            return condition.getPredicate((BlockStateContainer) values[0]);
        };
        Harness first = new Harness();
        Predicate<IBlockState> expected = lookup(first, container, original);
        for (int i = 0; i < 1000; i++) {
            check(lookup(first, container, original) == expected, "identical container recompiled");
        }
        check(compilations.get() == 1, "one compilation expected");
        check(expected.apply(Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE)),
                "granite predicate changed");
        check(!expected.apply(Blocks.STONE.getDefaultState()), "predicate application must not be cached");
        lookup(first, new BlockStateContainer(Blocks.STONE, BlockStone.VARIANT), original);
        lookup(new Harness(), container, original);
        check(compilations.get() == 3, "containers and selector instances must be independent");

        Harness empty = new Harness();
        AtomicInteger nullCalls = new AtomicInteger();
        Operation<Predicate<IBlockState>> nullResult = values -> { nullCalls.incrementAndGet(); return null; };
        check(lookup(empty, container, nullResult) == null && lookup(empty, container, nullResult) == null, "null result changed");
        check(nullCalls.get() == 1, "null predicate was not cached");
        Harness retry = new Harness();
        for (int i = 0; i < 2; i++) {
            try {
                lookup(retry, container, values -> { throw new IllegalArgumentException("bad condition"); });
                throw new AssertionError("condition error swallowed");
            } catch (IllegalArgumentException expectedFailure) { }
        }
        check(lookup(retry, container, original) != null, "failed compilation poisoned cache");

        Harness parallel = new Harness();
        AtomicInteger parallelCalls = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(8);
        try {
            List<Future<Predicate<IBlockState>>> jobs = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                jobs.add(workers.submit(() -> {
                    start.await();
                    return lookup(parallel, container, values -> { parallelCalls.incrementAndGet(); return expected; });
                }));
            }
            start.countDown();
            for (Future<Predicate<IBlockState>> job : jobs) check(job.get(10, TimeUnit.SECONDS) == expected, "parallel result changed");
            check(parallelCalls.get() == 1, "parallel model workers recompiled one condition");
        } finally {
            workers.shutdownNow();
        }
        verifyRelease(args[0], args[1]);
        System.out.println("PASS: selector compilation reuse, independent state results, parallel safety and SRG release target");
    }

    @SuppressWarnings("unchecked")
    private static Predicate<IBlockState> lookup(Harness selector, BlockStateContainer container,
            Operation<Predicate<IBlockState>> original) throws Exception {
        try {
            return (Predicate<IBlockState>) LOOKUP.invoke(selector, container, original);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new AssertionError(cause);
        }
    }

    private static void verifyRelease(String releasePath, String srgPath) throws Exception {
        String descriptor = "(Lnet/minecraft/block/state/BlockStateContainer;)Lcom/google/common/base/Predicate;";
        try (JarFile release = new JarFile(releasePath); JarFile minecraft = new JarFile(srgPath)) {
            ClassNode target = read(minecraft, "net/minecraft/client/renderer/block/model/multipart/Selector.class");
            check(target.methods.stream().anyMatch(method -> method.name.equals("func_188166_a") && method.desc.equals(descriptor)),
                    "SRG target does not exist");
            ClassNode mixin = read(release, "com/arcanecore/mixin/SelectorPredicateCacheMixin.class");
            MethodNode wrapper = mixin.methods.stream().filter(method -> method.name.equals("arcaneCore$reusePredicate"))
                    .findFirst().orElseThrow(() -> new AssertionError("missing wrapper"));
            boolean matched = false;
            List<AnnotationNode> annotations = new ArrayList<>();
            if (wrapper.visibleAnnotations != null) annotations.addAll(wrapper.visibleAnnotations);
            if (wrapper.invisibleAnnotations != null) annotations.addAll(wrapper.invisibleAnnotations);
            for (AnnotationNode annotation : annotations) {
                if (!annotation.desc.endsWith("/WrapMethod;")) continue;
                for (int i = 0; i < annotation.values.size(); i += 2) {
                    if (annotation.values.get(i).equals("method")) {
                        List<?> selectors = (List<?>) annotation.values.get(i + 1);
                        matched = selectors.contains("func_188166_a" + descriptor) && selectors.contains("getPredicate" + descriptor);
                    }
                }
            }
            check(matched, "release wrapper must support MCP and SRG explicitly");
            JsonObject config = new JsonParser().parse(new InputStreamReader(
                    release.getInputStream(release.getJarEntry("mixins.arcane_core.json")), StandardCharsets.UTF_8)).getAsJsonObject();
            check(config.getAsJsonArray("integrationClient").toString().contains("SelectorPredicateCacheMixin"),
                    "client mixin not registered");
            check(com.arcanecore.compat.IntegrationRequirements.forMixin("SelectorPredicateCacheMixin")
                    .enabled(mod -> mod == com.arcanecore.compat.OptionalMod.STELLAR_CORE), "missing optional integration rule");
        }
    }

    private static ClassNode read(JarFile jar, String path) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(jar.getInputStream(jar.getJarEntry(path))).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return node;
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    private static final class Harness extends SelectorPredicateCacheMixin { }
}
