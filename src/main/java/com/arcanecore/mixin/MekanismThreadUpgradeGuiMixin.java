package com.arcanecore.mixin;

import com.arcanecore.mekanism.MekanismThreadUpgradeSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/** Fixes the displayed thread-upgrade count and effect in Mekanism's GUI. */
@Pseudo
@Mixin(targets = "mekanism.client.gui.element.window.GuiUpgradeWindow", remap = false)
public abstract class MekanismThreadUpgradeGuiMixin {
    @Redirect(method = "renderForeground(II)V",
            at = @At(value = "INVOKE",
                    target = "Lmekanism/common/base/IUpgradeTile;getInstalledUpgrades(Lmekanism/common/Upgrade;)I"),
            require = 0, remap = false)
    private int arcaneCore$displayInstalled(@Coerce Object tile, @Coerce Object upgrade) {
        return MekanismThreadUpgradeSupport.displayInstalledCount(tile, upgrade);
    }

    @Redirect(method = "renderForeground(II)V",
            at = @At(value = "INVOKE",
                    target = "Lmekanism/common/Upgrade;getMaxInstalled()I"),
            require = 0, remap = false)
    private int arcaneCore$displayMaximum(@Coerce Object upgrade) {
        return MekanismThreadUpgradeSupport.displayMaximum(this, upgrade);
    }

    @Redirect(method = "renderForeground(II)V",
            at = @At(value = "INVOKE",
                    target = "Lmekanism/common/util/UpgradeUtils;getInfo(Lnet/minecraft/tileentity/TileEntity;Lmekanism/common/Upgrade;)Ljava/util/List;"),
            require = 0, remap = false)
    private List<?> arcaneCore$displayEffect(@Coerce Object tile, @Coerce Object upgrade) {
        return MekanismThreadUpgradeSupport.displayInfo(tile, upgrade);
    }
}

