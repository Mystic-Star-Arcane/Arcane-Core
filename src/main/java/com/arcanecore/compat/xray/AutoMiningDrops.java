package com.arcanecore.compat.xray;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import java.util.UUID;

/** Only drops from a server-confirmed automatic harvest are moved. XRay itself is client-only. */
public final class AutoMiningDrops {
    private static final AutoMiningDropTracker TRACKER = new AutoMiningDropTracker();
    private static SimpleNetworkWrapper network;
    private static long serverTick;

    private AutoMiningDrops() { }

    public static void initialize() {
        if (network != null) return;
        // Both sides need the channel, even when a dedicated server does not install client-only XRay.
        network = NetworkRegistry.INSTANCE.newSimpleChannel("arcane_auto_drop");
        network.registerMessage(TargetHandler.class, TargetMessage.class, 0, Side.SERVER);
        MinecraftForge.EVENT_BUS.register(AutoMiningDrops.class);
    }

    public static void sendTarget(int dimension, BlockPos pos) {
        if (network != null) network.sendToServer(new TargetMessage(dimension, pos));
    }

    private static boolean reachable(EntityPlayerMP player, BlockPos pos) {
        double reach = player.interactionManager.getBlockReachDistance();
        return Double.isFinite(reach) && reach >= 0
                && player.world.isBlockLoaded(pos, false) && player.world.getWorldBorder().contains(pos)
                && AutoMineSession.distanceSq(player.getPositionEyes(1.0F), pos) <= reach * reach;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        EntityPlayer player = event.getPlayer();
        if (event.getWorld().isRemote || !(player instanceof EntityPlayerMP) || player instanceof FakePlayer) return;
        EntityPlayerMP miner = (EntityPlayerMP) player;
        if (!TRACKER.hasTarget(miner.getUniqueID())) return;
        if (miner.isEntityAlive() && !miner.isSpectator() && !miner.isCreative() && reachable(miner, event.getPos())) {
            TRACKER.harvest(miner.getUniqueID(), miner.dimension, event.getPos(), serverTick);
        }
    }

    /** Called BEFORE World computes the spawn chunk; moving in EntityJoinWorldEvent is too late. */
    public static void routeItem(World world, Entity entity) {
        if (world.isRemote || !(entity instanceof EntityItem) || !TRACKER.hasDrops()) return;
        UUID owner = TRACKER.owner(world.provider.getDimension(), entity.posX, entity.posY, entity.posZ, serverTick);
        if (owner == null) return;
        EntityPlayer player = world.getPlayerEntityByUUID(owner);
        if (player instanceof EntityPlayerMP) moveToFeet(entity, (EntityPlayerMP) player);
    }

    public static boolean claimChain(EntityPlayerMP player, BlockPos origin) {
        return TRACKER.claimChain(player.getUniqueID(), player.dimension, origin, serverTick);
    }

    public static Entity moveToFeet(Entity entity, EntityPlayerMP player) {
        if (player.isEntityAlive() && !player.isSpectator()) {
            relocateItem(entity, player.world, player.posX, player.posY, player.posZ);
        }
        return entity;
    }

    static void relocateItem(Entity entity, World world, double x, double y, double z) {
        if (!(entity instanceof EntityItem) || entity.world != world || entity.isDead) return;
        // Retain the original entity, stack/NBT, ownership, age and pickup delay. XP is untouched.
        entity.setPosition(x, y + 0.1D, z);
        entity.motionX = entity.motionY = entity.motionZ = 0;
        entity.fallDistance = 0;
        entity.velocityChanged = true;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) TRACKER.advance(++serverTick);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!event.player.world.isRemote) TRACKER.forget(event.player.getUniqueID());
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!event.player.world.isRemote) TRACKER.forget(event.player.getUniqueID());
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) TRACKER.forgetDimension(event.getWorld().provider.getDimension());
    }

    public static final class TargetMessage implements IMessage {
        private int dimension;
        private BlockPos pos;

        public TargetMessage() { }
        public TargetMessage(int dimension, BlockPos pos) {
            this.dimension = dimension;
            this.pos = pos == null ? null : pos.toImmutable();
        }

        @Override public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt();
            pos = buffer.readBoolean() ? new BlockPos(buffer.readInt(), buffer.readInt(), buffer.readInt()) : null;
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension);
            buffer.writeBoolean(pos != null);
            if (pos != null) buffer.writeInt(pos.getX()).writeInt(pos.getY()).writeInt(pos.getZ());
        }
    }

    public static final class TargetHandler implements IMessageHandler<TargetMessage, IMessage> {
        @Override public IMessage onMessage(TargetMessage message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            WorldServer world = player.getServerWorld();
            world.addScheduledTask(() -> {
                if (player.world != world || player.dimension != message.dimension) return;
                BlockPos pos = message.pos;
                if (pos != null && (!player.isEntityAlive() || player.isSpectator() || player.isCreative()
                        || !reachable(player, pos))) pos = null;
                TRACKER.target(player.getUniqueID(), player.dimension, pos, serverTick);
            });
            return null;
        }
    }
}
