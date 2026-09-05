package com.arcanecore;

import baubles.api.BaublesApi;
import baubles.api.BaubleTypeEx;
import baubles.api.cap.IBaublesItemHandler;
import baubles.api.registries.ItemData;
import baubles.api.registries.TypeData;
import baubles.lib.util.ItemQuery;
import io.netty.buffer.ByteBuf;
import lumien.randomthings.item.ItemTimeInABottle;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Connects Random Things' Time in a Bottle to a native BaublesEX slot. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class TimeBottleIntegration {
    private static final Logger LOGGER = LogManager.getLogger("arcane_core-time-bottle");
    private static final String TYPE_NAME = "time_in_a_bottle";
    private static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("arcane_core_time_bottle");

    private static BaubleTypeEx timeBottleType;
    private static boolean networkRegistered;
    private static boolean itemRegistered;

    private TimeBottleIntegration() {
    }

    public static void preInit() {
        ensureTypeRegistered();
        if (!networkRegistered) {
            NETWORK.registerMessage(UseTimeBottleMessageHandler.class, UseTimeBottleMessage.class, 0, Side.SERVER);
            networkRegistered = true;
        }
    }

    private static void ensureTypeRegistered() {
        if (timeBottleType == null) {
            timeBottleType = TypeData.registerType(
                    TYPE_NAME,
                    1,
                    0,
                    Collections.<BaubleTypeEx>emptyList()
            );
        }
    }

    /** This runs before BaublesEX freezes its type registry and slot layout. */
    @SubscribeEvent
    public static void registerBaubleType(RegistryEvent.Register<BaubleTypeEx> event) {
        ensureTypeRegistered();
    }

    /** All item registries are complete by postInit, so the Random Things item can be wrapped here. */
    public static void init() {
        if (itemRegistered) {
            return;
        }
        if (timeBottleType == null) {
            try {
                timeBottleType = TypeData.getTypeByName(TYPE_NAME);
            } catch (Throwable error) {
                LOGGER.warn("Unable to resolve BaublesEX time bottle slot type", error);
            }
        }
        ItemTimeInABottle timeBottle = findTimeBottle();
        if (timeBottle == null || timeBottleType == null) {
            LOGGER.warn("Random Things Time in a Bottle or its BaublesEX slot type was not found");
            return;
        }

        ItemData.registerBauble(ItemQuery.of(timeBottle), timeBottleType);
        itemRegistered = true;
        LOGGER.info("Registered Random Things Time in a Bottle in BaublesEX slot {}", TYPE_NAME);
    }

    private static ItemTimeInABottle findTimeBottle() {
        for (ResourceLocation id : Item.REGISTRY.getKeys()) {
            Item item = Item.REGISTRY.getObject(id);
            if (item instanceof ItemTimeInABottle) {
                return (ItemTimeInABottle) item;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote) {
            return;
        }
        EntityPlayer player = event.player;
        List<BottleRef> bottles = collectBottles(player);
        if (bottles.isEmpty()) {
            return;
        }

        // Baubles inventory stacks do not go through EntityPlayer's normal item update loop.
        for (BottleRef bottle : bottles) {
            if (bottle.baubleSlot >= 0) {
                ensureTimeData(bottle.stack);
                bottle.stack.getItem().onUpdate(
                        bottle.stack,
                        player.world,
                        player,
                        bottle.baubleSlot,
                        false
                );
                bottle.sync();
            }
        }
        keepOnlyBottleWithMostTime(bottles);
    }

    private static List<BottleRef> collectBottles(EntityPlayer player) {
        List<BottleRef> bottles = new ArrayList<>();
        for (ItemStack stack : player.inventory.mainInventory) {
            if (isTimeBottle(stack)) {
                bottles.add(new BottleRef(stack, null, -1));
            }
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            if (isTimeBottle(stack)) {
                bottles.add(new BottleRef(stack, null, -1));
            }
        }

        try {
            IBaublesItemHandler handler = BaublesApi.getBaublesHandler(player);
            if (handler != null) {
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    ItemStack stack = handler.getStackInSlot(slot);
                    if (isTimeBottle(stack)) {
                        bottles.add(new BottleRef(stack, handler, slot));
                    }
                }
            }
        } catch (Throwable error) {
            // A capability can briefly be unavailable while a player changes dimensions.
            LOGGER.debug("Could not inspect BaublesEX inventory", error);
        }
        return bottles;
    }

    private static void keepOnlyBottleWithMostTime(List<BottleRef> bottles) {
        BottleRef winner = null;
        int greatest = Integer.MIN_VALUE;
        for (BottleRef bottle : bottles) {
            int stored = getStoredTime(bottle.stack);
            if (winner == null || stored > greatest) {
                winner = bottle;
                greatest = stored;
            }
        }
        if (winner == null) {
            return;
        }
        for (BottleRef bottle : bottles) {
            if (bottle != winner && getStoredTime(bottle.stack) != 0) {
                setStoredTime(bottle.stack, 0);
                bottle.sync();
            }
        }
    }

    private static BottleRef findBottleWithMostTime(EntityPlayer player) {
        BottleRef winner = null;
        int greatest = Integer.MIN_VALUE;
        for (BottleRef bottle : collectBottles(player)) {
            int stored = getStoredTime(bottle.stack);
            if (winner == null || stored > greatest) {
                winner = bottle;
                greatest = stored;
            }
        }
        return winner;
    }

    public static boolean isTimeBottle(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemTimeInABottle;
    }

    private static void ensureTimeData(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            stack.getOrCreateSubCompound("timeData");
        }
    }

    private static int getStoredTime(ItemStack stack) {
        if (!isTimeBottle(stack)) {
            return 0;
        }
        ensureTimeData(stack);
        try {
            return ItemTimeInABottle.getStoredTime(stack);
        } catch (Throwable error) {
            LOGGER.debug("Could not read Time in a Bottle storage", error);
            return 0;
        }
    }

    private static void setStoredTime(ItemStack stack, int time) {
        if (!isTimeBottle(stack)) {
            return;
        }
        ensureTimeData(stack);
        try {
            ItemTimeInABottle.setStoredTime(stack, Math.max(0, time));
        } catch (Throwable error) {
            LOGGER.warn("Could not update Time in a Bottle storage", error);
        }
    }

    private static void useTimeBottle(EntityPlayerMP player) {
        RayTraceResult hit = player.rayTrace(5.0D, 1.0F);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.getBlockPos() == null) {
            return;
        }

        BottleRef bottle = findBottleWithMostTime(player);
        if (bottle == null) {
            return;
        }
        ensureTimeData(bottle.stack);

        ItemStack originalMainHand = player.getHeldItem(EnumHand.MAIN_HAND);
        player.setHeldItem(EnumHand.MAIN_HAND, bottle.stack);
        try {
            float hitX = (float) (hit.hitVec.x - hit.getBlockPos().getX());
            float hitY = (float) (hit.hitVec.y - hit.getBlockPos().getY());
            float hitZ = (float) (hit.hitVec.z - hit.getBlockPos().getZ());
            EnumFacing side = hit.sideHit == null ? EnumFacing.UP : hit.sideHit;
            ((ItemTimeInABottle) bottle.stack.getItem()).onItemUseFirst(
                    player,
                    player.world,
                    hit.getBlockPos(),
                    side,
                    hitX,
                    hitY,
                    hitZ,
                    EnumHand.MAIN_HAND
            );
        } catch (Throwable error) {
            LOGGER.warn("Could not use Time in a Bottle from the keyboard shortcut", error);
        } finally {
            player.setHeldItem(EnumHand.MAIN_HAND, originalMainHand);
            bottle.sync();
            keepOnlyBottleWithMostTime(collectBottles(player));
        }
    }

    public static void requestUseFromClient() {
        if (networkRegistered) {
            NETWORK.sendToServer(new UseTimeBottleMessage());
        }
    }

    private static final class BottleRef {
        private final ItemStack stack;
        private final IBaublesItemHandler handler;
        private final int baubleSlot;

        private BottleRef(ItemStack stack, IBaublesItemHandler handler, int baubleSlot) {
            this.stack = stack;
            this.handler = handler;
            this.baubleSlot = baubleSlot;
        }

        private void sync() {
            if (handler == null || baubleSlot < 0) {
                return;
            }
            // Mutating the same ItemStack does not pass through Slot#putStack. Tell
            // BaublesEX that this slot's NBT changed so its client sync sees the new time.
            handler.onContentsChanged(baubleSlot);
        }
    }

    public static final class UseTimeBottleMessage implements IMessage {
        @Override
        public void fromBytes(ByteBuf buf) {
        }

        @Override
        public void toBytes(ByteBuf buf) {
        }
    }

    public static final class UseTimeBottleMessageHandler implements IMessageHandler<UseTimeBottleMessage, IMessage> {
        @Override
        public IMessage onMessage(UseTimeBottleMessage message, MessageContext context) {
            if (context.getServerHandler() != null) {
                EntityPlayerMP player = context.getServerHandler().player;
                player.getServerWorld().addScheduledTask(() -> useTimeBottle(player));
            }
            return null;
        }
    }
}
