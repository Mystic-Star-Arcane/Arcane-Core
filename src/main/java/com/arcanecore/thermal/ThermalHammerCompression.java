package com.arcanecore.thermal;

import com.arcanecore.ArcaneCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.relauncher.Side;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Player-bound 3x3 compression selection and its optional Thermal GUI/network hooks. */
public final class ThermalHammerCompression {
    public static final int GUI_ID = 0x4152;
    private static final String MARK_KEY_PREFIX = "arcane_core_thermal_hammer_mark_";
    private static final String NEXT_SLOT_KEY = "arcane_core_thermal_hammer_next_slot";
    public static final int SLOT_COUNT = 54;
    private static final Set<String> HAMMER_IDS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    "hammer_copper", "hammer_tin", "hammer_silver", "hammer_lead",
                    "hammer_aluminum", "hammer_nickel", "hammer_platinum", "hammer_steel",
                    "hammer_electrum", "hammer_invar", "hammer_bronze", "hammer_constantan",
                    "hammer_iron", "hammer_diamond", "hammer_gold")));
    private static SimpleNetworkWrapper network;
    private static boolean initialized;

    private ThermalHammerCompression() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        network = NetworkRegistry.INSTANCE.newSimpleChannel("arcane_hammer");
        network.registerMessage(SetMarkedItemHandler.class, SetMarkedItemMessage.class, 0, Side.SERVER);
        NetworkRegistry.INSTANCE.registerGuiHandler(ArcaneCore.INSTANCE, new HammerGuiHandler());
        initialized = true;
    }

    public static boolean isHammer(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = stack.getItem().getRegistryName();
        return id != null && "thermalfoundation".equals(id.getResourceDomain())
                && HAMMER_IDS.contains(id.getResourcePath().replace("tool.", ""));
    }

    public static ItemStack getMarkedItem(EntityPlayer player, int index) {
        if (player == null || index < 0 || index >= SLOT_COUNT) {
            return ItemStack.EMPTY;
        }
        NBTTagCompound persisted = getPersistedData(player, false);
        if (persisted == null) {
            return ItemStack.EMPTY;
        }
        String key = MARK_KEY_PREFIX + index;
        if (!persisted.hasKey(key, 10)) {
            if (index != 0 || !persisted.hasKey("arcane_core_thermal_hammer_mark", 10)) {
                return ItemStack.EMPTY;
            }
            key = "arcane_core_thermal_hammer_mark";
        }
        ItemStack stack = new ItemStack(persisted.getCompoundTag(key));
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        stack.setCount(1);
        return stack;
    }

    public static void setMarkedItem(EntityPlayer player, int index, ItemStack stack) {
        if (player == null || player.world.isRemote || index < 0 || index >= SLOT_COUNT) {
            return;
        }
        NBTTagCompound persisted = getPersistedData(player, true);
        String key = MARK_KEY_PREFIX + index;
        if (stack == null || stack.isEmpty()) {
            persisted.removeTag(key);
            if (index == 0) {
                persisted.removeTag("arcane_core_thermal_hammer_mark");
            }
            stack = ItemStack.EMPTY;
        } else {
            stack = stack.copy();
            stack.setCount(1);
            persisted.setTag(key, stack.writeToNBT(new NBTTagCompound()));
        }
        if (player.openContainer instanceof ContainerThermalHammer) {
            ContainerThermalHammer container = (ContainerThermalHammer) player.openContainer;
            container.setMarkedItem(index, stack);
            container.detectAndSendChanges();
        }
    }

    public static void copyMarkedItem(EntityPlayer original, EntityPlayer replacement) {
        for (int index = 0; index < SLOT_COUNT; index++) {
            ItemStack marked = getMarkedItem(original, index);
            if (!marked.isEmpty()) {
                setMarkedItem(replacement, index, marked);
            }
        }
    }

    public static int getNextSlot(EntityPlayer player) {
        NBTTagCompound persisted = getPersistedData(player, false);
        return persisted == null ? 0 : Math.floorMod(persisted.getInteger(NEXT_SLOT_KEY), SLOT_COUNT);
    }

    public static void setNextSlot(EntityPlayer player, int index) {
        if (player != null && !player.world.isRemote) {
            getPersistedData(player, true).setInteger(NEXT_SLOT_KEY, Math.floorMod(index, SLOT_COUNT));
        }
    }

    public static void sendMarkedItemFromClient(int index, ItemStack stack) {
        if (network != null) {
            network.sendToServer(new SetMarkedItemMessage(index, stack));
        }
    }

    private static NBTTagCompound getPersistedData(EntityPlayer player, boolean create) {
        NBTTagCompound root = player.getEntityData();
        if (root.hasKey("PlayerPersisted", 10)) {
            return root.getCompoundTag("PlayerPersisted");
        }
        if (!create) {
            return null;
        }
        NBTTagCompound persisted = new NBTTagCompound();
        root.setTag("PlayerPersisted", persisted);
        return persisted;
    }

    private static final class HammerGuiHandler implements IGuiHandler {
        @Override
        public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
            return id == GUI_ID ? new ContainerThermalHammer(player) : null;
        }

        @Override
        public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
            if (id != GUI_ID) {
                return null;
            }
            try {
                Class<?> gui = Class.forName("com.arcanecore.client.GuiThermalHammer");
                return gui.getConstructor(EntityPlayer.class).newInstance(player);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Unable to create Thermal hammer GUI", error);
            }
        }
    }

    public static final class SetMarkedItemMessage implements IMessage {
        private int index;
        private ItemStack stack = ItemStack.EMPTY;

        public SetMarkedItemMessage() {
        }

        private SetMarkedItemMessage(int index, ItemStack stack) {
            this.index = index;
            this.stack = stack == null ? ItemStack.EMPTY : stack.copy();
            if (!this.stack.isEmpty()) {
                this.stack.setCount(1);
            }
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeByte(index);
            buffer.writeBoolean(!stack.isEmpty());
            if (!stack.isEmpty()) {
                ByteBufUtils.writeTag(buffer, stack.writeToNBT(new NBTTagCompound()));
            }
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            index = buffer.readUnsignedByte();
            stack = buffer.readBoolean()
                    ? new ItemStack(ByteBufUtils.readTag(buffer))
                    : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                stack.setCount(1);
            }
        }
    }

    public static final class SetMarkedItemHandler
            implements IMessageHandler<SetMarkedItemMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetMarkedItemMessage message, MessageContext context) {
            final EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    if (player.openContainer instanceof ContainerThermalHammer
                            && message.index >= 0 && message.index < SLOT_COUNT) {
                        setMarkedItem(player, message.index, message.stack);
                    }
                }
            });
            return null;
        }
    }
}
