package com.arcanecore.compat.thaumicconcilium;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.DamageSource;

/** Extends only the elemental's fire gate, retaining the original damage source and amount. */
public final class QuicksilverFireAttacks {
    private QuicksilverFireAttacks() { }

    public static boolean passesFireGate(DamageSource source) {
        if (source.isFireDamage()) return true;
        Entity direct = source.getImmediateSource();
        if (direct instanceof EntityArrow) return direct.isBurning();
        if (!(direct instanceof EntityLivingBase) || direct != source.getTrueSource()) return false;
        // An enchanted shooter's weapon must not turn projectiles, thorns or
        // explosions into melee attacks. These are vanilla's melee source IDs.
        String type = source.getDamageType();
        return ("player".equals(type) || "mob".equals(type))
                && EnchantmentHelper.getFireAspectModifier((EntityLivingBase) direct) > 0;
    }
}
