package com.arcanecore.compat.thaumicconcilium;

import com.buuz135.thaumicjei.category.InfusionCategory;
import com.buuz135.thaumicjei.util.AspectUtils;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.recipe.IFocus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.opengl.GL11;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;

/**
 * Adds Thaumic Concilium's additional infusion aspects to ThaumicJEI's
 * existing infusion recipe view without changing either dependency.
 */
public class CrystalInfusionWrapper extends InfusionCategory.InfusionWrapper {
    private static final int BG_X = 0;
    private static final int BG_Y = 0;
    private static final int BG_W = 64;
    private static final int BG_H = 64;

    private final AspectList extraAspects;

    public CrystalInfusionWrapper(InfusionRecipe recipe, AspectList extraAspects) {
        super(recipe);
        this.extraAspects = extraAspects;
    }

    @Override
    public void drawInfo(Minecraft minecraft, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        super.drawInfo(minecraft, recipeWidth, recipeHeight, mouseX, mouseY);

        if (extraAspects == null || extraAspects.size() == 0) {
            return;
        }

        GL11.glPushMatrix();
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        GL11.glEnable(3042);
        GL11.glBlendFunc(770, 771);
        minecraft.renderEngine.bindTexture(new ResourceLocation(
                "thaumicconcilium", "textures/gui/crystal_book.png"));
        Gui.drawModalRectWithCustomSizedTexture(BG_X, BG_Y, 0, 0,
                BG_W, BG_H, BG_W, BG_H);
        GL11.glDisable(3042);
        GL11.glPopMatrix();

        Aspect[] aspects = extraAspects.getAspectsSortedByAmount();
        if (aspects.length == 1) {
            Aspect aspect = aspects[0];
            int iconX = BG_X + (BG_W - 16) / 2;
            int iconY = BG_Y + (BG_H - 16) / 2;
            AspectUtils.renderAspectList(new AspectList().add(aspect,
                    extraAspects.getAmount(aspect)), iconX, iconY, minecraft);
        } else {
            int y = BG_Y + 1;
            for (Aspect aspect : aspects) {
                AspectUtils.renderAspectList(new AspectList().add(aspect,
                        extraAspects.getAmount(aspect)), BG_X + 1, y, minecraft);
                y += 16;
            }
        }
    }

    @Override
    public boolean handleClick(Minecraft minecraft, int mouseX, int mouseY, int mouseButton) {
        Aspect clicked = findAspect(mouseX, mouseY);
        if (clicked != null && ThaumicConciliumJeiPlugin.runtime != null) {
            AspectList focusAspect = new AspectList().add(clicked, extraAspects.getAmount(clicked));
            IFocus<AspectList> focus = mouseButton == 0
                    ? ThaumicConciliumJeiPlugin.runtime.getRecipeRegistry()
                    .createFocus(IFocus.Mode.INPUT, focusAspect)
                    : ThaumicConciliumJeiPlugin.runtime.getRecipeRegistry()
                    .createFocus(IFocus.Mode.OUTPUT, focusAspect);
            ThaumicConciliumJeiPlugin.runtime.getRecipesGui().show(focus);
            return true;
        }
        return super.handleClick(minecraft, mouseX, mouseY, mouseButton);
    }

    @Override
    public List<String> getTooltipStrings(int mouseX, int mouseY) {
        List<String> base = super.getTooltipStrings(mouseX, mouseY);
        Aspect aspect = findAspect(mouseX, mouseY);
        if (aspect == null) {
            return base;
        }

        List<String> tooltip = base == null ? new ArrayList<String>() : new ArrayList<String>(base);
        tooltip.add(TextFormatting.AQUA + aspect.getName());
        tooltip.add(TextFormatting.GRAY + aspect.getLocalizedDescription());
        return tooltip;
    }

    private Aspect findAspect(int mouseX, int mouseY) {
        if (extraAspects == null || extraAspects.size() == 0) {
            return null;
        }
        Aspect[] aspects = extraAspects.getAspectsSortedByAmount();
        if (aspects.length == 1) {
            int iconX = BG_X + (BG_W - 16) / 2;
            int iconY = BG_Y + (BG_H - 16) / 2;
            return mouseX >= iconX && mouseX <= iconX + 16
                    && mouseY >= iconY && mouseY <= iconY + 16 ? aspects[0] : null;
        }

        int y = BG_Y + 1;
        for (Aspect aspect : aspects) {
            if (mouseX >= BG_X + 1 && mouseX <= BG_X + 17
                    && mouseY >= y && mouseY <= y + 16) {
                return aspect;
            }
            y += 16;
        }
        return null;
    }
}
