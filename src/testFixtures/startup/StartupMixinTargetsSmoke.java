import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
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
