package com.arcanecore.compat.astralsorcery;

import com.arcanecore.mixin.AstralScorchingHeatDropsMixin;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.List;
import java.util.jar.JarFile;

/** Checks recipe yields and the two actual Astral call sites without starting Minecraft. */
public final class AstralScorchingHeatSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        Method copy = AstralScorchingHeatDropsMixin.class.getDeclaredMethod(
                "arcaneCore$preserveSmeltingYield", ItemStack.class, int.class);
        copy.setAccessible(true);
        AstralScorchingHeatDropsMixin handler = new AstralScorchingHeatDropsMixin() { };

        ItemStack raw = new ItemStack(Items.BLAZE_POWDER);
        ItemStack recipe = new ItemStack(Items.IRON_NUGGET, 6);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("recipeData", "preserved");
        recipe.setTagCompound(tag);
        FurnaceRecipes.instance().addSmeltingRecipe(raw, recipe, 0.1F);
        ItemStack output = FurnaceRecipes.instance().getSmeltingResult(raw);
        ItemStack normal = (ItemStack) copy.invoke(handler, output, 1);
        ItemStack fortune = (ItemStack) copy.invoke(handler, output, 1);
        check(normal.getCount() == 6 && fortune.getCount() == 6,
                "both base and Fortune drops preserve the six-nugget recipe");
        check(normal != output && fortune != output && normal != fortune, "every drop is a fresh copy");
        check(normal.getItem() == Items.IRON_NUGGET
                && "preserved".equals(normal.getTagCompound().getString("recipeData")),
                "preserve recipe item and NBT");
        normal.setCount(1);
        normal.getTagCompound().setString("recipeData", "changed");
        check(output.getCount() == 6 && fortune.getCount() == 6
                && "preserved".equals(output.getTagCompound().getString("recipeData")),
                "neither the furnace recipe nor other drops are mutated");
        ItemStack ordinary = (ItemStack) copy.invoke(handler, new ItemStack(Items.IRON_INGOT), 1);
        check(ordinary.getCount() == 1 && ordinary.getItem() == Items.IRON_INGOT,
                "ordinary one-output recipes remain unchanged");
        ItemStack differentYield = (ItemStack) copy.invoke(handler, new ItemStack(Items.DYE, 9, 4), 1);
        check(differentYield.getCount() == 9 && differentYield.getMetadata() == 4,
                "honor arbitrary recipe counts and metadata, not a hardcoded six");
        check(((ItemStack) copy.invoke(handler, ItemStack.EMPTY, 1)).isEmpty(), "empty results stay empty");

        if (args.length > 0) {
            verifyCallSites(args[0], null);
            if (args.length > 1) verifyCallSites(args[0], args[1]);
        }
        System.out.println("Astral Scorching Heat smoke test passed: recipe quantities, Fortune copies, NBT and metadata.");
    }

    private static void verifyCallSites(String astralPath, String mixinPath) throws Exception {
        try (JarFile astral = new JarFile(astralPath);
             JarFile built = mixinPath == null ? null : new JarFile(mixinPath)) {
            String entry = "com/arcanecore/mixin/AstralScorchingHeatDropsMixin.class";
            ClassNode mixin;
            try (InputStream stream = built == null
                    ? AstralScorchingHeatSmokeTest.class.getResourceAsStream("/" + entry)
                    : built.getInputStream(built.getJarEntry(entry))) {
                mixin = read(stream);
            }
            ClassNode target;
            try (InputStream stream = astral.getInputStream(astral.getJarEntry(
                    "hellfirepvp/astralsorcery/common/event/listener/EventHandlerServer.class"))) {
                target = read(stream);
            }
            String bonusEntry = "com/arcanecore/compat/ffd/UraniumIrradiumDrops.class";
            ClassNode bonus;
            try (InputStream stream = built == null
                    ? AstralScorchingHeatSmokeTest.class.getResourceAsStream("/" + bonusEntry)
                    : built.getInputStream(built.getJarEntry(bonusEntry))) {
                bonus = read(stream);
            }
            EventPriority bonusPriority = eventPriority(bonus, "onHarvestDrops");
            EventPriority smeltPriority = eventPriority(target, "onHarvest");
            check(EventPriority.HIGH.ordinal() < bonusPriority.ordinal(),
                    "uranium bonus is added after FFD converts the regular ore drops");
            check(bonusPriority.ordinal() < smeltPriority.ordinal(),
                    "raw_irradium bonus must exist before the installed Astral smelting handler runs");
            int redirects = 0;
            for (MethodNode handler : mixin.methods) {
                if (handler.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : handler.visibleAnnotations) {
                    if (!"Lorg/spongepowered/asm/mixin/injection/Redirect;".equals(annotation.desc)) continue;
                    AnnotationNode at = (AnnotationNode) value(annotation, "at");
                    String invocation = (String) value(at, "target");
                    int matches = 0;
                    for (MethodNode method : target.methods) {
                        if (!((List<?>) value(annotation, "method")).contains(method.name + method.desc)) continue;
                        for (AbstractInsnNode instruction : method.instructions.toArray()) {
                            if (!(instruction instanceof MethodInsnNode)) continue;
                            MethodInsnNode call = (MethodInsnNode) instruction;
                            if (("L" + call.owner + ";" + call.name + call.desc).equals(invocation)) matches++;
                        }
                    }
                    check(matches == 2, "installed Astral JAR has exactly the normal and Fortune copy call sites");
                    check(Integer.valueOf(2).equals(value(annotation, "require"))
                            && Integer.valueOf(2).equals(value(annotation, "allow")), "both call sites must be patched");
                    redirects++;
                }
            }
            check(redirects == 1, "one narrowly scoped drop-copy redirect");
            if (built != null) {
                check(built.getJarEntry("mixins.arcane_core.astralsorcery.json") != null,
                        "late Astral mixin configuration is included in the release JAR");
            }
            System.out.println("Actual Astral JAR: both Scorching Heat call sites verified against "
                    + (mixinPath == null ? "compiled mixin" : "reobfuscated release JAR") + ".");
            System.out.println("Uranium bonus ordering verified: FFD HIGH -> bonus " + bonusPriority
                    + " -> Scorching Heat " + smeltPriority + ".");
        }
    }

    private static EventPriority eventPriority(ClassNode type, String methodName) {
        for (MethodNode method : type.methods) {
            if (!methodName.equals(method.name) || method.visibleAnnotations == null) continue;
            for (AnnotationNode annotation : method.visibleAnnotations) {
                if ("Lnet/minecraftforge/fml/common/eventhandler/SubscribeEvent;".equals(annotation.desc)) {
                    return EventPriority.valueOf(((String[]) value(annotation, "priority"))[1]);
                }
            }
        }
        throw new AssertionError("Missing harvest subscription: " + type.name + "." + methodName);
    }

    private static ClassNode read(InputStream stream) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(stream).accept(node, 0);
        return node;
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation field: " + key);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
