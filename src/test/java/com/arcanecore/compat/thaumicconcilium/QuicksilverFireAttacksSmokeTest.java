package com.arcanecore.compat.thaumicconcilium;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumHandSide;
import net.minecraft.world.World;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.jar.JarFile;

/** Tests actual sources/entities and the exact installed elemental fire gate without starting the game. */
public final class QuicksilverFireAttacksSmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        LivingDummy attacker = new LivingDummy();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        attacker.held = sword;
        DamageSource playerHit = new EntityDamageSource("player", attacker);
        DamageSource mobHit = DamageSource.causeMobDamage(attacker);
        check(!QuicksilverFireAttacks.passesFireGate(playerHit), "an ordinary weapon remains blocked");
        check(!QuicksilverFireAttacks.passesFireGate(mobHit), "an ordinary mob hit remains blocked");
        sword.addEnchantment(Enchantments.FIRE_ASPECT, 1);
        check(QuicksilverFireAttacks.passesFireGate(playerHit), "Fire Aspect I allows direct player damage");
        check(QuicksilverFireAttacks.passesFireGate(mobHit), "Fire Aspect also works for an equipped mob");
        check(!playerHit.isFireDamage() && playerHit.getTrueSource() == attacker,
                "the shared source and attacker attribution are untouched");
        check(!QuicksilverFireAttacks.passesFireGate(new EntityDamageSource("thorns", attacker))
                        && !QuicksilverFireAttacks.passesFireGate(new EntityDamageSource("explosion.player", attacker)),
                "Fire Aspect is not applied to thorns or explosions");
        ArrowDummy arrow = new ArrowDummy();
        DamageSource arrowHit = DamageSource.causeArrowDamage(arrow, attacker);
        check(!QuicksilverFireAttacks.passesFireGate(arrowHit), "an unlit arrow stays blocked despite its shooter's sword");
        arrow.burning = true;
        check(QuicksilverFireAttacks.passesFireGate(arrowHit), "a burning arrow passes the fire gate");
        check(!arrowHit.isFireDamage() && arrowHit.getImmediateSource() == arrow && arrowHit.getTrueSource() == attacker,
                "arrow damage type, direct projectile and shooter are preserved");
        check(QuicksilverFireAttacks.passesFireGate(DamageSource.causeArrowDamage(arrow, null)),
                "a burning dispenser arrow also works");
        arrow.burning = false;
        sword = new ItemStack(Items.BOW);
        sword.addEnchantment(Enchantments.FLAME, 1);
        attacker.held = sword;
        check(!QuicksilverFireAttacks.passesFireGate(playerHit), "Flame on a held bow is not Fire Aspect melee damage");
        check(QuicksilverFireAttacks.passesFireGate(DamageSource.IN_FIRE)
                        && QuicksilverFireAttacks.passesFireGate(DamageSource.ON_FIRE)
                        && QuicksilverFireAttacks.passesFireGate(DamageSource.LAVA),
                "existing fire damage keeps working");
        check(!QuicksilverFireAttacks.passesFireGate(DamageSource.DROWN)
                        && !QuicksilverFireAttacks.passesFireGate(DamageSource.GENERIC)
                        && !QuicksilverFireAttacks.passesFireGate(new EntityDamageSourceIndirect("indirectMagic", arrow, attacker)),
                "unrelated environmental and indirect damage keeps the original gate");
        verifyRelease(args[0], args[1]);
        System.out.println("Quicksilver attacks passed: Fire Aspect melee and burning arrows, unchanged damage source/attribution, "
                + "unlit arrows and unrelated attacks blocked, exact installed fire gate redirect.");
    }

    private static void verifyRelease(String releasePath, String installedPath) throws Exception {
        try (JarFile release = new JarFile(releasePath); JarFile installed = new JarFile(installedPath)) {
            String mixinPath = "com/arcanecore/mixin/ThaumicConciliumQuicksilverDamageMixin.class";
            ClassNode mixin = read(release, mixinPath);
            ClassNode target = read(installed, "com/keletu/thaumicconcilium/entity/EntityQuicksilverElemental.class");
            int redirects = 0;
            for (MethodNode handler : mixin.methods) {
                if (handler.visibleAnnotations == null) continue;
                for (AnnotationNode annotation : handler.visibleAnnotations) {
                    if (!annotation.desc.endsWith("/Redirect;")) continue;
                    redirects++;
                    check(handler.desc.equals("(Lnet/minecraft/util/DamageSource;)Z"),
                            "the hook changes only the gate; it cannot replace the attack amount");
                    String selector = (String) ((List<?>) value(annotation, "method")).get(0);
                    String callSelector = (String) value((AnnotationNode) value(annotation, "at"), "target");
                    int hits = 0;
                    for (MethodNode method : target.methods) {
                        if (!selector.equals(method.name + method.desc)) continue;
                        for (AbstractInsnNode instruction : method.instructions.toArray()) {
                            if (!(instruction instanceof MethodInsnNode)) continue;
                            MethodInsnNode call = (MethodInsnNode) instruction;
                            if (callSelector.equals("L" + call.owner + ";" + call.name + call.desc)) hits++;
                        }
                    }
                    check(hits == 1 && Integer.valueOf(1).equals(value(annotation, "require"))
                                    && Integer.valueOf(1).equals(value(annotation, "allow")),
                            "exactly the elemental's one fire gate is redirected");
                }
            }
            check(redirects == 1 && release.getJarEntry("mixins.arcane_core.thaumicconcilium.json") != null,
                    "the optional integration and its single narrow hook are shipped");
        }
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (InputStream input = jar.getInputStream(jar.getJarEntry(name))) {
            ClassNode result = new ClassNode();
            new ClassReader(input).accept(result, 0);
            return result;
        }
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation value: " + key);
    }

    private static final class LivingDummy extends EntityLivingBase {
        private ItemStack held = ItemStack.EMPTY;
        private LivingDummy() { super(null); }
        @Override public Iterable<ItemStack> getArmorInventoryList() { return Collections.emptyList(); }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) {
            return slot == EntityEquipmentSlot.MAINHAND && held != null ? held : ItemStack.EMPTY;
        }
        @Override public void setItemStackToSlot(EntityEquipmentSlot slot, ItemStack stack) {
            if (slot == EntityEquipmentSlot.MAINHAND) held = stack;
        }
        @Override public EnumHandSide getPrimaryHand() { return EnumHandSide.RIGHT; }
    }

    private static final class ArrowDummy extends EntityTippedArrow {
        private boolean burning;
        private ArrowDummy() { super((World) null); }
        @Override public boolean isBurning() { return burning; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
