package com.arcanecore.client;

import com.arcanecore.compat.xray.AutoMineSession;
import com.arcanecore.compat.xray.AutoMiningDrops;
import com.xray.reference.block.BlockData;
import com.xray.xray.Controller;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/** Loaded and registered only on a client with XRay installed. */
public final class XRayAutoMining {
    private static final KeyBinding TOGGLE = new KeyBinding("key.arcane_core.xray_auto_mine",
            Keyboard.KEY_X, "key.categories.arcane_core");
    private static final AutoMineSession SESSION = new AutoMineSession();
    private static final Map<IBlockState, Boolean> HIGHLIGHT_CACHE = new IdentityHashMap<>();
    private static final MiningAccess ACCESS = new MiningAccess();
    private static boolean registered;
    private static boolean enabled; // Deliberately off by default; never start digging on login.
    private static boolean wasDrawing;
    private static WorldClient lastWorld;
    private static int clientTick;
    private static int lastMiningTick = -1;
    private static BlockPos lastDropTarget;
    private static int lastDropPacketTick;

    private XRayAutoMining() { }

    public static void register() {
        if (registered) return;
        ClientRegistry.registerKeyBinding(TOGGLE);
        MinecraftForge.EVENT_BUS.register(XRayAutoMining.class);
        AutoMiningInputBridge.install(XRayAutoMining::handleMining);
        registered = true;
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.keyBindAttack.isKeyDown()) trackDrops(null);
        while (TOGGLE.isPressed()) {
            if (mc.player == null || mc.currentScreen != null) continue;
            enabled = !enabled;
            if (!enabled) SESSION.suspend(ACCESS);
            mc.player.sendStatusMessage(new TextComponentTranslation(enabled
                    ? "arcane_core.xray_auto_mine.enabled" : "arcane_core.xray_auto_mine.disabled"), true);
        }
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseInputEvent event) {
        // Clear before vanilla processes an initial click, which may instantly break a block.
        if (Minecraft.getMinecraft().gameSettings.keyBindAttack.isKeyDown()) trackDrops(null);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        clientTick++;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != lastWorld) {
            // Never send an old world's ABORT packet into a new dimension/connection.
            SESSION.reset(null);
            lastDropTarget = null;
            HIGHLIGHT_CACHE.clear();
            lastWorld = mc.world;
            enabled = false;
            wasDrawing = false;
        }
        boolean drawing = Controller.drawOres();
        if (drawing != wasDrawing) {
            resetSession();
            wasDrawing = drawing;
        }
        if (!eligible(mc) || !drawing || !enabled) SESSION.suspend(ACCESS);
        // A GUI can edit XRay's enabled entries; refresh immediately after it closes.
        if (mc.currentScreen != null || (clientTick & 3) == 0) HIGHLIGHT_CACHE.clear();
    }

    public static void resetSession() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.isCallingFromMinecraftThread()) {
            mc.addScheduledTask(XRayAutoMining::resetSession);
            return;
        }
        SESSION.reset(mc.world == lastWorld && mc.player != null ? ACCESS : null);
        HIGHLIGHT_CACHE.clear();
    }

    /** Called at vanilla's continuous attack step, not from a rendering callback. */
    public static boolean handleMining(boolean manualAttack) {
        Minecraft mc = Minecraft.getMinecraft();
        if (manualAttack || mc.gameSettings.keyBindAttack.isKeyDown()) {
            trackDrops(null);
            SESSION.release();
            return false;
        }
        if (!enabled || !Controller.drawOres() || !eligible(mc)) {
            SESSION.suspend(ACCESS);
            return false;
        }
        if (lastMiningTick != clientTick) {
            lastMiningTick = clientTick;
            SESSION.tick(ACCESS);
        }
        // Prevent vanilla's no-attack branch from clearing our current block damage.
        return true;
    }

    private static boolean eligible(Minecraft mc) {
        return mc.player != null && mc.world != null && mc.playerController != null
                && mc.currentScreen == null && mc.inGameHasFocus && !mc.isGamePaused()
                && !mc.player.isDead && mc.player.getHealth() > 0 && !mc.player.isSpectator()
                && !mc.player.isCreative() && !mc.player.isHandActive()
                && !mc.gameSettings.keyBindUseItem.isKeyDown();
    }

    private static void trackDrops(BlockPos pos) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.getConnection() == null) {
            lastDropTarget = null;
            return;
        }
        if (Objects.equals(lastDropTarget, pos) && (pos == null || clientTick - lastDropPacketTick < 20)) return;
        AutoMiningDrops.sendTarget(mc.player.dimension, pos);
        lastDropTarget = pos == null ? null : pos.toImmutable();
        lastDropPacketTick = clientTick;
    }

    private static final class MiningAccess implements AutoMineSession.Access {
        private Minecraft mc() { return Minecraft.getMinecraft(); }

        @Override public Vec3d eyes() { return mc().player.getPositionEyes(1.0F); }
        @Override public double reach() { return mc().playerController.getBlockReachDistance(); }
        @Override public boolean loaded(BlockPos pos) {
            return mc().world.isBlockLoaded(pos, false) && mc().world.getWorldBorder().contains(pos);
        }
        @Override public IBlockState state(BlockPos pos) { return mc().world.getBlockState(pos); }
        @Override public boolean highlighted(IBlockState state) {
            Boolean cached = HIGHLIGHT_CACHE.get(state);
            if (cached != null) return cached;
            Map<String, BlockData> blocks = Controller.getBlockStore().getStore();
            BlockData data = blocks.get(state.toString());
            if (data == null) data = blocks.get(state.getBlock().getDefaultState().toString());
            boolean highlighted = !Controller.blackList.contains(state.getBlock())
                    && data != null && data.isDrawing();
            HIGHLIGHT_CACHE.put(state, highlighted);
            return highlighted;
        }
        @Override public boolean canHarvest(BlockPos pos, IBlockState state) {
            return state.getBlock().canHarvestBlock(mc().world, pos, mc().player);
        }
        @Override public float progress(BlockPos pos, IBlockState state) {
            return state.getPlayerRelativeBlockHardness(mc().player, mc().world, pos);
        }
        @Override public boolean damage(BlockPos pos) {
            // Send before vanilla's START/STOP digging packets, including instant-break blocks.
            trackDrops(pos);
            Vec3d eyes = eyes();
            EnumFacing face = EnumFacing.getFacingFromVector((float) (eyes.x - pos.getX() - 0.5),
                    (float) (eyes.y - pos.getY() - 0.5), (float) (eyes.z - pos.getZ() - 0.5));
            boolean accepted = mc().playerController.onPlayerDamageBlock(pos, face);
            if (accepted) mc().player.swingArm(EnumHand.MAIN_HAND);
            return accepted;
        }
        @Override public boolean isMining() { return mc().playerController.getIsHittingBlock(); }
        @Override public void cancel() {
            if (mc().player != null && mc().world != null && mc().playerController != null) {
                mc().playerController.resetBlockRemoving();
            }
            trackDrops(null);
        }
    }
}
