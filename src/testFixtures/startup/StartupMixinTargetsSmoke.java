import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.jar.JarFile;

/** Verifies selectors against the installed target without loading Minecraft classes. */
public final class StartupMixinTargetsSmoke {
    public static void main(String[] args) throws Exception {
        ClassNode target = new ClassNode();
        try (JarFile jar = new JarFile(args[0])) {
            new ClassReader(jar.getInputStream(jar.getJarEntry(
                    "github/kasuminova/stellarcore/client/model/vanillacache/VanillaModelDiskCache.class")))
                    .accept(target, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        ClassNode mixin = new ClassNode();
        new ClassReader(Files.readAllBytes(Paths.get(args[1])))
                .accept(mixin, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        String saveDescriptor = "(Ljava/io/File;JLjava/util/Map;)V";
        requireMethod(target, "save", saveDescriptor);
        requireMethod(target, "saveBlockstates", saveDescriptor);
        String handlerDescriptor = "(Ljava/util/Map;Ljava/io/File;JLjava/util/Map;)Ljava/util/Map;";
        requireMethod(mixin, "arcaneCore$mergeModels", handlerDescriptor);
        requireMethod(mixin, "arcaneCore$mergeBlockstates", handlerDescriptor);
        MethodNode saveAsync = requireMethod(target, "saveAsync", "(Ljava/io/File;)V");
        int allocations = 0;
        int constructors = 0;
        for (AbstractInsnNode instruction : saveAsync.instructions) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW
                    && ((TypeInsnNode) instruction).desc.equals("java/lang/Thread")) {
                allocations++;
            }
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("java/lang/Thread") && call.name.equals("<init>")
                        && call.desc.equals("(Ljava/lang/Runnable;Ljava/lang/String;)V")) {
                    constructors++;
                }
            }
        }
        if (allocations != 1 || constructors != 1) {
            throw new AssertionError("Cache writer constructor no longer matches the redirect");
        }
        System.out.println("PASS: installed cache target descriptors, captured arguments and writer constructor");
        verifyModelHotspots(args[2], args[3], args[4]);
    }

    private static void verifyModelHotspots(String ctmJar, String ffdJar, String compiledRoot) throws Exception {
        ClassNode ctm = readClass(ctmJar, "team/chisel/ctm/client/util/ResourceUtil.class");
        MethodNode metadata = requireMethod(ctm, "getMetadata",
                "(Lnet/minecraft/util/ResourceLocation;)Lteam/chisel/ctm/client/texture/IMetadataSectionCTM;");
        requireAccess(metadata.access, Opcodes.ACC_STATIC, "CTM getMetadata");
        requireMethod(ctm, "invalidateCaches", "()V");
        int constructors = 0;
        for (AbstractInsnNode instruction : metadata.instructions) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("java/io/IOException") && call.name.equals("<init>")
                        && call.desc.equals("(Ljava/lang/String;Ljava/lang/Throwable;)V")) {
                    constructors++;
                }
            }
        }
        if (constructors != 1) throw new AssertionError("CTM metadata constructor redirect changed");
        ClassNode ctmMixin = readCompiledClass(compiledRoot, "CTMMetadataFailureCacheMixin");
        requireMethod(ctmMixin, "arcaneCore$rememberFailedMetadata",
                "(Ljava/lang/String;Ljava/lang/Throwable;Lnet/minecraft/util/ResourceLocation;)Ljava/io/IOException;");
        requireMethod(ctmMixin, "arcaneCore$reuseFailedMetadata",
                "(Lnet/minecraft/util/ResourceLocation;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V");

        ClassNode ffd = readClass(ffdJar, "xy177/farmersfuturedelight/api/WaterloggedBlockApi.class");
        requireField(ffd, "RENDERED_BLOCKS", "Ljava/util/Set;", Opcodes.ACC_STATIC | Opcodes.ACC_FINAL);
        requireField(ffd, "RENDERED_MODELS", "Ljava/util/Set;", Opcodes.ACC_STATIC | Opcodes.ACC_FINAL);
        for (String name : new String[] { "registerRenderedBlock", "unregisterRenderedBlock",
                "registerRenderedModel", "unregisterRenderedModel", "isRenderedModel" }) {
            boolean block = name.endsWith("Block");
            MethodNode method = requireMethod(ffd, name,
                    (block ? "(Lnet/minecraft/block/Block;)" : "(Lnet/minecraft/util/ResourceLocation;)")
                            + (name.equals("isRenderedModel") ? "Z" : "V"));
            requireAccess(method.access, Opcodes.ACC_STATIC | Opcodes.ACC_SYNCHRONIZED, name);
        }
        ClassNode ffdMixin = readCompiledClass(compiledRoot, "FFDWaterloggedModelIndexMixin");
        requireMethod(ffdMixin, "arcaneCore$lookupRenderedModel",
                "(Lnet/minecraft/util/ResourceLocation;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V");
        requireMethod(ffdMixin, "arcaneCore$invalidateBlockNames",
                "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V");
        System.out.println("PASS: installed CTM constructor/argument targets and FFD fields/synchronized methods");
    }

    private static ClassNode readClass(String jarPath, String entry) throws Exception {
        ClassNode node = new ClassNode();
        try (JarFile jar = new JarFile(jarPath)) {
            if (jar.getJarEntry(entry) == null) throw new AssertionError("Missing target class: " + entry);
            new ClassReader(jar.getInputStream(jar.getJarEntry(entry)))
                    .accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return node;
    }

    private static ClassNode readCompiledClass(String root, String simpleName) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(Files.readAllBytes(Paths.get(root, "com", "arcanecore", "mixin", simpleName + ".class")))
                .accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return node;
    }

    private static void requireAccess(int actual, int required, String target) {
        if ((actual & required) != required) throw new AssertionError("Target access changed: " + target);
    }

    private static void requireField(ClassNode node, String name, String descriptor, int access) {
        for (FieldNode field : node.fields) {
            if (field.name.equals(name) && field.desc.equals(descriptor)) {
                requireAccess(field.access, access, node.name + "." + name);
                return;
            }
        }
        throw new AssertionError("Missing field: " + node.name + "." + name);
    }

    private static MethodNode requireMethod(ClassNode node, String name, String descriptor) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(descriptor)) {
                return method;
            }
        }
        throw new AssertionError("Missing method: " + node.name + "." + name + descriptor);
    }
}
