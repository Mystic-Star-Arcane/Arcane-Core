package com.arcanecore.mixin;

import hellfirepvp.astralsorcery.common.data.research.ProgressionTier;
import hellfirepvp.astralsorcery.common.item.crystal.CrystalProperties;
import hellfirepvp.astralsorcery.common.item.crystal.base.ItemRockCrystalBase;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.Optional;

/** Shows crystal properties without granting or changing any player research. */
@Mixin(value = ItemRockCrystalBase.class, remap = false)
public abstract class AstralCrystalTooltipMixin {
    @Redirect(
            method = "addCrystalPropertyToolTip(Lnet/minecraft/item/ItemStack;Ljava/util/List;)Ljava/util/Optional;",
            at = @At(
                    value = "INVOKE",
                    target = "Lhellfirepvp/astralsorcery/common/item/crystal/CrystalProperties;addPropertyTooltip(Lhellfirepvp/astralsorcery/common/item/crystal/CrystalProperties;Ljava/util/List;I)Ljava/util/Optional;",
                    remap = false
            ),
            remap = false,
            require = 1,
            allow = 1
    )
    private Optional<Boolean> arcaneCore$showCrystalProperties(
            CrystalProperties properties, List<String> tooltip, int maxSize) {
        // The tier is only used to format this tooltip; actual progression stays intact.
        return CrystalProperties.addPropertyTooltip(properties, tooltip,
                GuiScreen.isShiftKeyDown(), ProgressionTier.BRILLIANCE, maxSize);
    }
}
