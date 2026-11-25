package com.arcanecore.client;

import com.arcanecore.thermal.ContainerThermalHammer;
import com.arcanecore.thermal.ThermalHammerCompression;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.resources.I18n;

import java.awt.Rectangle;

/** Chest-style selector showing the chosen ingredient as a 3x3 recipe. */
public final class GuiThermalHammer extends GuiContainer {
    private static final ResourceLocation CHEST_TEXTURE =
            new ResourceLocation("textures/gui/container/generic_54.png");
    private final ContainerThermalHammer hammerContainer;

    public GuiThermalHammer(EntityPlayer player) {
        this(new ContainerThermalHammer(player));
    }

    private GuiThermalHammer(ContainerThermalHammer container) {
        super(container);
        hammerContainer = container;
        xSize = 176;
        ySize = 222;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        mc.getTextureManager().bindTexture(CHEST_TEXTURE);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRenderer.drawString(I18n.format("gui.arcane_core.thermal_hammer.title"), 8, 6, 0x404040);
    }

    public Rectangle getIngredientTargetArea(int index) {
        if (index < 0 || index >= 9) {
            return new Rectangle();
        }
        net.minecraft.inventory.Slot slot = inventorySlots.inventorySlots.get(index);
        return new Rectangle(guiLeft + slot.xPos, guiTop + slot.yPos, 16, 16);
    }

    public void setIngredientFromJei(ItemStack stack) {
        ItemStack marked = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        if (!marked.isEmpty()) {
            marked.setCount(1);
        }
        hammerContainer.setMarkedItem(marked);
        ThermalHammerCompression.sendMarkedItemFromClient(marked);
    }
}
