package com.arcanecore.compat.thermal;

import com.arcanecore.client.GuiThermalHammer;
import com.arcanecore.compat.IntegrationRequirements;
import com.arcanecore.compat.ModCompat;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IGhostIngredientHandler;
import net.minecraft.item.ItemStack;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lets JEI ingredients be dragged onto any of the 54 independent hammer slots. */
@JEIPlugin
public final class ThermalHammerJeiPlugin implements IModPlugin {
    @Override
    public void register(IModRegistry registry) {
        if (ModCompat.enabled(IntegrationRequirements.THERMAL_HAMMER_TOOLS)) {
            registry.addGhostIngredientHandler(GuiThermalHammer.class, new GhostHandler());
        }
    }

    private static final class GhostHandler implements IGhostIngredientHandler<GuiThermalHammer> {
        @Override
        public <I> List<Target<I>> getTargets(
                final GuiThermalHammer gui, I ingredient, boolean doStart) {
            if (!(ingredient instanceof ItemStack) || ((ItemStack) ingredient).isEmpty()) {
                return Collections.emptyList();
            }
            List<Target<I>> targets = new ArrayList<Target<I>>(54);
            for (int index = 0; index < 54; index++) {
                final int slot = index;
                targets.add(new Target<I>() {
                    @Override
                    public Rectangle getArea() {
                        return gui.getIngredientTargetArea(slot);
                    }

                    @Override
                    public void accept(I value) {
                        if (value instanceof ItemStack) {
                            gui.setIngredientFromJei(slot, (ItemStack) value);
                        }
                    }
                });
            }
            return targets;
        }

        @Override
        public void onComplete() {
        }

        @Override
        public boolean shouldHighlightTargets() {
            return true;
        }
    }
}
