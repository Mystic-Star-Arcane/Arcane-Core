package com.arcanecore.client;

import com.arcanecore.thermal.ContainerThermalHammer;
import com.arcanecore.thermal.ThermalHammerCompression;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import java.awt.Rectangle;
import java.util.Collections;

/** Double-chest selector with 54 independently marked recipe ingredients. */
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

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    public Rectangle getIngredientTargetArea(int index) {
        if (index < 0 || index >= 54) {
            return new Rectangle();
        }
        Slot slot = inventorySlots.inventorySlots.get(index);
        return new Rectangle(guiLeft + slot.xPos, guiTop + slot.yPos, 16, 16);
    }

    public void setIngredientFromJei(int index, ItemStack stack) {
        ItemStack marked = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        if (!marked.isEmpty()) {
            marked.setCount(1);
        }
        hammerContainer.setMarkedItem(index, marked);
        ThermalHammerCompression.sendMarkedItemFromClient(index, marked);
    }

    @Override
    protected void renderHoveredToolTip(int mouseX, int mouseY) {
        super.renderHoveredToolTip(mouseX, mouseY);
        Slot hovered = getSlotUnderMouse();
        if (hovered != null && hovered.slotNumber >= 0 && hovered.slotNumber < 54
                && hovered.getStack().isEmpty()) {
            drawHoveringText(Collections.singletonList(
                            I18n.format("gui.arcane_core.thermal_hammer.slot_hint")),
                    mouseX, mouseY, fontRenderer);
        }
    }
}
