package com.arcanecore;

import lumien.randomthings.item.ItemTimeInABottle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

import java.util.List;

@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID, value = Side.CLIENT)
public final class TimeBottleClientEvents {
    public static final KeyBinding USE_TIME_BOTTLE = new KeyBinding(
            "key.arcane_core.use_time_bottle",
            Keyboard.KEY_T,
            "key.categories.arcane_core"
    );

    private TimeBottleClientEvents() {
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.KeyInputEvent event) {
        if (!USE_TIME_BOTTLE.isPressed() || Minecraft.getMinecraft().currentScreen != null) {
            return;
        }
        TimeBottleIntegration.requestUseFromClient();
    }

    @SubscribeEvent
    public static void refreshTimeBottleTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ItemTimeInABottle)) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        if (player == null) {
            player = Minecraft.getMinecraft().player;
        }
        if (player == null || player.world == null) {
            return;
        }

        // Rebuild from the current NBT so the value stays live while the BaublesEX GUI is open.
        List<String> tooltip = event.getToolTip();
        tooltip.clear();
        ((ItemTimeInABottle) stack.getItem()).addInformation(stack, player.world, tooltip, event.getFlags());
    }
}
