package com.arcanecore.compat.ffd;

import io.netty.buffer.ByteBuf;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import java.util.function.Consumer;

/** Small server-to-client notifications for FFD's custom campfire particle. */
public final class CoalSmokeNetwork {
    private static final SimpleNetworkWrapper NETWORK =
            NetworkRegistry.INSTANCE.newSimpleChannel("arcane_coal_smoke");
    private static volatile Consumer<SmokeMessage> clientReceiver = message -> { };
    private static boolean enabled;

    private CoalSmokeNetwork() {
    }

    public static void initialize() {
        enabled = Loader.isModLoaded("farmers_future_delight");
        NETWORK.registerMessage(SmokeHandler.class, SmokeMessage.class, 0, Side.CLIENT);
    }

    public static void setClientReceiver(Consumer<SmokeMessage> receiver) {
        clientReceiver = receiver;
    }

    public static void send(TileEntity furnace) {
        World world = furnace.getWorld();
        if (!enabled || world == null || world.isRemote) {
            return;
        }
        BlockPos pos = furnace.getPos();
        SmokeMessage message = new SmokeMessage(world.provider.getDimension(), pos,
                world.rand.nextInt(50), world.rand.nextInt(50), world.rand.nextInt(50));
        NETWORK.sendToAllAround(message, new NetworkRegistry.TargetPoint(message.dimension,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 64.0D));
    }

    public static final class SmokeMessage implements IMessage {
        public int dimension;
        private BlockPos furnace = BlockPos.ORIGIN;
        private int offsetX;
        private int offsetY;
        private int offsetZ;

        public SmokeMessage() {
        }

        public SmokeMessage(int dimension, BlockPos furnace, int offsetX, int offsetY, int offsetZ) {
            this.dimension = dimension;
            this.furnace = furnace;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.offsetZ = offsetZ;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt();
            furnace = BlockPos.fromLong(buffer.readLong());
            offsetX = buffer.readUnsignedByte();
            offsetY = buffer.readUnsignedByte();
            offsetZ = buffer.readUnsignedByte();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension);
            buffer.writeLong(furnace.toLong());
            buffer.writeByte(offsetX);
            buffer.writeByte(offsetY);
            buffer.writeByte(offsetZ);
        }

        // Integer tenths avoid sending unnecessary coordinate precision.
        public double x() { return furnace.getX() - 2.0D + offsetX / 10.0D; }
        public double y() { return furnace.getY() - 2.0D + offsetY / 10.0D; }
        public double z() { return furnace.getZ() - 2.0D + offsetZ / 10.0D; }
    }

    public static final class SmokeHandler implements IMessageHandler<SmokeMessage, IMessage> {
        @Override
        public IMessage onMessage(SmokeMessage message, MessageContext context) {
            if (context.side == Side.CLIENT) {
                clientReceiver.accept(message);
            }
            return null;
        }
    }
}
