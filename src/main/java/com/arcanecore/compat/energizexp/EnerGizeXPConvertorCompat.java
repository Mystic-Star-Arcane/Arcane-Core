package com.arcanecore.compat.energizexp;

import com.arcanecore.ArcaneCore;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.registries.IForgeRegistry;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Runtime compatibility implementation for EnerGizeXP's XP converters. */
public final class EnerGizeXPConvertorCompat {
    public static final String TILE_ENTITY_CLASS =
            "mods.favoslav.energizexp.blocks.xpconv.XpConvTileEntity";
    public static final String XP_BLOCK_CLASS =
            "mods.favoslav.energizexp.blocks.xpconv.XpConvBlock";
    private static final String XP_CONTAINER_CLASS =
            "mods.favoslav.energizexp.blocks.xpconv.XpConvContainer";
    private static final String XP_GUI_CLASS =
            "mods.favoslav.energizexp.client.gui.XpConvGui";

    public static final String ULTIMATE_ID = ArcaneCore.MOD_ID + ":xpconv_ultimate";
    private static final String ULTIMATE_TITLE = "xpconv_ultimate";
    private static final int ULTIMATE_CAPACITY_XP = 12000;
    private static final int ULTIMATE_MAX_ENERGY = 100000;
    private static final int ULTIMATE_ENERGY_PER_CYCLE = 5000;
    private static final int ULTIMATE_LEVELS_PER_CYCLE = 50;
    // Match EnerGizeXP's machine casing/lead blocks instead of inheriting
    // Block's zero-hardness and unset-harvest defaults from XpConvBlock.
    private static final float ULTIMATE_HARDNESS = 5.0F;
    private static final float ULTIMATE_RESISTANCE = 10.0F;
    private static final String ULTIMATE_HARVEST_TOOL = "pickaxe";
    private static final int ULTIMATE_HARVEST_LEVEL = 0;
    private static final String LEVEL_QUEUE_TAG = "ArcaneCoreLevelQueue";

    private static final Map<TileEntity, LevelQueue> LEVEL_QUEUES =
            Collections.synchronizedMap(new WeakHashMap<TileEntity, LevelQueue>());

    private static volatile Block ultimateBlock;
    private static volatile Item ultimateItem;

    private EnerGizeXPConvertorCompat() {
    }

    /** Replaces the original tick, which used arbitrary XP-fluid units. */
    public static boolean update(TileEntity tile) {
        try {
            World world = tile.getWorld();
            if (world == null || world.isRemote) {
                return true;
            }

            normalizeUltimate(tile);
            String title = getTitle(tile);
            boolean levelMode = isLevelMode(title);
            LevelQueue queue = levelMode ? queueFor(tile) : null;
            Object tank = getTank(tile);
            Fluid experience = getExperienceFluid();
            if (tank == null || experience == null) {
                return true;
            }
            convertStoredFluidToThermalExperience(tank, experience);

            int cycle = getInt(tile, "getCycle") + 1;
            boolean changed = false;
            if (cycle >= 10) {
                int energyPerCycle = getInt(tile, "getEnergyPerCycle");
                int energy = getInt(tile, "getEnergyLevel");
                int capacity = getInt(tank, "getCapacity");
                int amount = outputAmountMb(title);
                int available = Math.max(0, capacity - getInt(tank, "getFluidAmount"));

                if (energy >= energyPerCycle && amount > 0 && amount <= available) {
                    int filled = fillInternal(tank, new FluidStack(experience, amount));
                    if (filled > 0) {
                        setInt(tile, "setEnergyLevel", energy - energyPerCycle);
                        if (levelMode) {
                            queue.add(levelsPerCycle(title), filled);
                        }
                        tile.markDirty();
                        changed = true;
                    }
                }
                cycle = 0;
            }
            setInt(tile, "setCycle", cycle);

            // Preserve EnerGizeXP's automatic adjacent-fluid push.  Pipes can
            // also pull the same ThermalFoundation fluid through the capability.
            for (EnumFacing side : EnumFacing.values()) {
                TileEntity adjacent = world.getTileEntity(tile.getPos().offset(side));
                if (adjacent == null) {
                    continue;
                }
                IFluidHandler handler = adjacent.getCapability(
                        net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY,
                        side.getOpposite());
                if (handler == null) {
                    continue;
                }
                FluidStack offered = drain(tank, 1000, false);
                if (offered == null || offered.amount <= 0) {
                    continue;
                }
                int accepted = handler.fill(offered, true);
                if (accepted > 0) {
                    FluidStack removed = drain(tank, accepted, true);
                    if (removed != null && removed.amount > 0) {
                        if (queue != null) {
                            queue.drainFromFront(removed.amount);
                        }
                        tile.markDirty();
                        changed = true;
                    }
                }
            }

            if (changed) {
                notifyClient(tile);
            }
            return true;
        } catch (Throwable ignored) {
            // Keep an optional compatibility layer from taking down startup or
            // world ticking if another mod supplies a different build.
            return true;
        }
    }

    /** Replaces XP-orb spawning with direct player XP or level changes. */
    public static boolean extractToPlayer(TileEntity tile, EntityPlayer player) {
        try {
            normalizeUltimate(tile);
            String title = getTitle(tile);
            Object tank = getTank(tile);
            if (tank == null) {
                return true;
            }

            if (isLevelMode(title)) {
                LevelQueue queue = queueFor(tile);
                int batches = queue.completeBatches();
                if (batches > 0) {
                    int amount = queue.completeAmount();
                    FluidStack removed = drain(tank, amount, true);
                    if (removed != null && removed.amount >= amount) {
                        int levels = queue.completeLevels();
                        queue.removeCompleteBatches(batches);
                        player.addExperienceLevel(levels);
                        tile.markDirty();
                        notifyClient(tile);
                    }
                }
            } else {
                int xp = getInt(tank, "getFluidAmount") / 20;
                if (xp > 0) {
                    FluidStack removed = drain(tank, xp * 20, true);
                    if (removed != null && removed.amount > 0) {
                        player.addExperience(xp);
                        tile.markDirty();
                        notifyClient(tile);
                    }
                }
            }
            return true;
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** Wraps only the externally exposed fluid capability so level batches can be tracked. */
    public static IFluidHandler wrapFluidHandler(TileEntity tile, Object tank) {
        if (tank instanceof IFluidHandler) {
            return new ExportHandler(tile, (IFluidHandler) tank);
        }
        return null;
    }

    public static void onExternalDrain(TileEntity tile, int amount) {
        if (amount > 0 && isLevelMode(safeTitle(tile))) {
            queueFor(tile).drainFromFront(amount);
            tile.markDirty();
        }
    }

    public static Object getTank(TileEntity tile) {
        return invoke(tile, "getXpFluidTank");
    }

    public static boolean isXpTile(Object value) {
        try {
            return value != null && Class.forName(TILE_ENTITY_CLASS).isInstance(value);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isUltimateTile(Object value) {
        return value instanceof TileEntity && ULTIMATE_TITLE.equals(safeTitle((TileEntity) value));
    }

    public static boolean isUltimateBlock(Object value) {
        if (!(value instanceof Block)) {
            return false;
        }
        ResourceLocation id = ((Block) value).getRegistryName();
        return id != null && ULTIMATE_ID.equals(id.toString());
    }

    /**
     * Returns the ItemBlock belonging to an XP converter block.
     *
     * The original EnerGizeXP blocks create their ItemBlock in the block
     * constructor, while the Ultimate block is created reflectively by this
     * compatibility layer. Looking the item up by the block's registry name
     * handles both cases and avoids falling back to an unrelated item when a
     * registry is still being assembled.
     */
    public static Item getConverterDropItem(Block block) {
        if (block == null) {
            return Items.AIR;
        }

        ResourceLocation id = block.getRegistryName();
        if (id != null) {
            Item registered = Item.REGISTRY.getObject(id);
            if (registered != null && registered != Items.AIR) {
                return registered;
            }

            if (ULTIMATE_ID.equals(id.toString())) {
                Item ultimate = getUltimateItem();
                if (ultimate != null && ultimate != Items.AIR) {
                    return ultimate;
                }
            }
        }

        Item fallback = Item.getItemFromBlock(block);
        return fallback == null ? Items.AIR : fallback;
    }

    public static TileEntity createUltimateTile() {
        try {
            Class<?> type = Class.forName(TILE_ENTITY_CLASS);
            Constructor<?> constructor = type.getConstructor(
                    String.class, int.class, int.class, int.class, int.class);
            return (TileEntity) constructor.newInstance(
                    ULTIMATE_TITLE,
                    ULTIMATE_CAPACITY_XP,
                    ULTIMATE_MAX_ENERGY,
                    ULTIMATE_LEVELS_PER_CYCLE,
                    ULTIMATE_ENERGY_PER_CYCLE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Object createServerContainer(EntityPlayer player, TileEntity tile) {
        return createGuiObject(XP_CONTAINER_CLASS, player, tile);
    }

    public static Object createClientGui(EntityPlayer player, TileEntity tile) {
        return createGuiObject(XP_GUI_CLASS, player, tile);
    }

    private static Object createGuiObject(String className, EntityPlayer player, TileEntity tile) {
        try {
            Class<?> tileType = Class.forName(TILE_ENTITY_CLASS);
            Class<?> type = Class.forName(className);
            Constructor<?> constructor = type.getConstructor(
                    net.minecraft.entity.player.InventoryPlayer.class, tileType);
            return constructor.newInstance(player.inventory, tile);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void registerUltimateBlock(IForgeRegistry<Block> registry) {
        try {
            ensureUltimateContent();
            if (ultimateBlock != null
                    && registry.getValue(new ResourceLocation(ULTIMATE_ID)) == null) {
                registry.register(ultimateBlock);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void registerUltimateItem(IForgeRegistry<Item> registry) {
        try {
            ensureUltimateContent();
            if (ultimateItem != null
                    && registry.getValue(new ResourceLocation(ULTIMATE_ID)) == null) {
                registry.register(ultimateItem);
            }
        } catch (Throwable ignored) {
        }
    }

    public static Item getUltimateItem() {
        try {
            ensureUltimateContent();
        } catch (Throwable ignored) {
        }
        return ultimateItem;
    }

    public static Block getUltimateBlock() {
        try {
            ensureUltimateContent();
        } catch (Throwable ignored) {
        }
        return ultimateBlock;
    }

    public static void addUltimateToCreativeTab(
            CreativeTabs tab, net.minecraft.util.NonNullList<ItemStack> items) {
        Item item = getUltimateItem();
        if (item == null || item == net.minecraft.init.Items.AIR || item.getCreativeTab() != tab) {
            return;
        }
        for (ItemStack stack : items) {
            if (stack.getItem() == item) {
                return;
            }
        }
        items.add(new ItemStack(item));
    }

    public static void writeState(TileEntity tile, NBTTagCompound tag) {
        if (!isLevelMode(safeTitle(tile))) {
            return;
        }
        NBTTagList list = new NBTTagList();
        LevelQueue queue = queueFor(tile);
        synchronized (queue) {
            for (LevelBatch batch : queue.batches) {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setInteger("Levels", batch.levels);
                entry.setInteger("FullMb", batch.fullMb);
                entry.setInteger("RemainingMb", batch.remainingMb);
                list.appendTag(entry);
            }
        }
        tag.setTag(LEVEL_QUEUE_TAG, list);
    }

    public static void readState(TileEntity tile, NBTTagCompound tag) {
        try {
            if (!isLevelMode(safeTitle(tile))) {
                LEVEL_QUEUES.remove(tile);
                return;
            }
            LevelQueue queue = new LevelQueue();
            if (tag.hasKey(LEVEL_QUEUE_TAG, Constants.NBT.TAG_LIST)) {
                NBTTagList list = tag.getTagList(LEVEL_QUEUE_TAG, Constants.NBT.TAG_COMPOUND);
                for (int i = 0; i < list.tagCount(); i++) {
                    NBTTagCompound entry = list.getCompoundTagAt(i);
                    int levels = Math.max(0, entry.getInteger("Levels"));
                    int fullMb = Math.max(0, entry.getInteger("FullMb"));
                    int remainingMb = Math.max(0, entry.getInteger("RemainingMb"));
                    if (levels > 0 && fullMb > 0 && remainingMb > 0) {
                        queue.batches.add(new LevelBatch(levels, fullMb, remainingMb));
                    }
                }
            }

            // Reconstruct old or first-load level batches if no compatibility
            // tag exists yet, without inventing a partial level.
            if (queue.batches.isEmpty()) {
                Object tank = getTank(tile);
                int batchMb = outputAmountMb(safeTitle(tile));
                int amount = tank == null ? 0 : getInt(tank, "getFluidAmount");
                if (batchMb > 0) {
                    int count = amount / batchMb;
                    for (int i = 0; i < count; i++) {
                        queue.add(levelsPerCycle(safeTitle(tile)), batchMb);
                    }
                }
            }
            LEVEL_QUEUES.put(tile, queue);
            normalizeUltimate(tile);
        } catch (Throwable ignored) {
        }
    }

    private static void ensureUltimateContent() throws Exception {
        if (ultimateBlock != null && ultimateItem != null) {
            return;
        }
        Class<?> type = Class.forName(XP_BLOCK_CLASS);
        Constructor<?> constructor = type.getConstructor(
                String.class, int.class, int.class, int.class, int.class, int.class);
        ultimateBlock = (Block) constructor.newInstance(
                "xpconv_ultimate",
                ULTIMATE_CAPACITY_XP,
                ULTIMATE_MAX_ENERGY,
                ULTIMATE_LEVELS_PER_CYCLE,
                ULTIMATE_ENERGY_PER_CYCLE,
                3);
        ultimateItem = (Item) invoke(ultimateBlock, "getItemBlock");
        ResourceLocation id = new ResourceLocation(ULTIMATE_ID);
        ultimateBlock.setRegistryName(id);
        ultimateItem.setRegistryName(id);
        ultimateBlock.setUnlocalizedName(ArcaneCore.MOD_ID + ".xpconv_ultimate");
        ultimateItem.setUnlocalizedName(ArcaneCore.MOD_ID + ".xpconv_ultimate");
        ultimateBlock.setHardness(ULTIMATE_HARDNESS);
        ultimateBlock.setResistance(ULTIMATE_RESISTANCE);
        ultimateBlock.setHarvestLevel(ULTIMATE_HARVEST_TOOL, ULTIMATE_HARVEST_LEVEL);
    }

    private static void normalizeUltimate(TileEntity tile) throws Exception {
        if (!isUltimateTile(tile)) {
            return;
        }
        setInt(tile, "setMaxXp", ULTIMATE_CAPACITY_XP);
        setInt(tile, "setMaxEnergy", ULTIMATE_MAX_ENERGY);
        setInt(tile, "setXpPerCycle", ULTIMATE_LEVELS_PER_CYCLE);
        setInt(tile, "setEnergyPerCycle", ULTIMATE_ENERGY_PER_CYCLE);

        Object tank = getTank(tile);
        int desiredCapacity = ULTIMATE_CAPACITY_XP * 20;
        if (tank != null && getInt(tank, "getCapacity") < desiredCapacity) {
            NBTTagCompound old = (NBTTagCompound) invoke(tank, "writeToNBT", new NBTTagCompound());
            Class<?> tankType = Class.forName(TILE_ENTITY_CLASS + "$XpFluidTank");
            Object replacement = tankType.getConstructor(int.class).newInstance(desiredCapacity);
            invoke(replacement, "readFromNBT", old);
            setField(tile, "xpFluidTank", replacement);
        }
    }

    private static Fluid getExperienceFluid() {
        Fluid fluid = FluidRegistry.getFluid("experience");
        return fluid != null ? fluid : FluidRegistry.getFluid("fluid_xp");
    }

    private static void convertStoredFluidToThermalExperience(Object tank, Fluid experience)
            throws Exception {
        FluidStack current = (FluidStack) invoke(tank, "getFluid");
        if (current != null && current.getFluid() != experience
                && "experience".equals(experience.getName())) {
            invoke(tank, "setFluid", new FluidStack(experience, current.amount));
        }
    }

    private static int outputAmountMb(String title) {
        if ("xpconv_basic".equals(title)) {
            return 20;
        }
        if ("xpconv_advanced".equals(title)) {
            return 50 * 20;
        }
        if ("xpconv_elite".equals(title)) {
            return totalExperienceForLevels(1) * 20;
        }
        if (ULTIMATE_TITLE.equals(title)) {
            return totalExperienceForLevels(ULTIMATE_LEVELS_PER_CYCLE) * 20;
        }
        return 0;
    }

    private static int levelsPerCycle(String title) {
        return ULTIMATE_TITLE.equals(title) ? ULTIMATE_LEVELS_PER_CYCLE : 1;
    }

    private static boolean isLevelMode(String title) {
        return "xpconv_elite".equals(title) || ULTIMATE_TITLE.equals(title);
    }

    private static int experienceForNextLevel(int level) {
        if (level >= 30) {
            return 9 * level - 158;
        }
        if (level >= 15) {
            return 5 * level - 38;
        }
        return 2 * level + 7;
    }

    private static int totalExperienceForLevels(int levels) {
        int total = 0;
        for (int level = 0; level < levels; level++) {
            total += experienceForNextLevel(level);
        }
        return total;
    }

    private static LevelQueue queueFor(TileEntity tile) {
        LevelQueue queue = LEVEL_QUEUES.get(tile);
        if (queue == null) {
            queue = new LevelQueue();
            LEVEL_QUEUES.put(tile, queue);
        }
        return queue;
    }

    private static String safeTitle(TileEntity tile) {
        try {
            return getTitle(tile);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String getTitle(TileEntity tile) throws Exception {
        return (String) invoke(tile, "getGuiTitle");
    }

    private static int fillInternal(Object tank, FluidStack stack) throws Exception {
        return ((Number) invoke(tank, "internalFill", stack, true)).intValue();
    }

    private static FluidStack drain(Object tank, int amount, boolean doDrain) throws Exception {
        return (FluidStack) invoke(tank, "drain", amount, doDrain);
    }

    private static int getInt(Object target, String getter) throws Exception {
        return ((Number) invoke(target, getter)).intValue();
    }

    private static void setInt(Object target, String setter, int value) throws Exception {
        invoke(target, setter, value);
    }

    private static void notifyClient(TileEntity tile) {
        World world = tile.getWorld();
        BlockPos pos = tile.getPos();
        if (world != null && pos != null) {
            net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 3);
        }
    }

    private static Object invoke(Object target, String name, Object... args) {
        if (target == null) {
            throw new IllegalStateException("null target for " + name);
        }
        try {
            Method method = findMethod(target.getClass(), name, args);
            if (method == null) {
                throw new NoSuchMethodException(target.getClass().getName() + "." + name);
            }
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (RuntimeException runtime) {
            throw runtime;
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Method findMethod(Class<?> type, String name, Object[] args) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterTypes().length != args.length) {
                    continue;
                }
                Class<?>[] parameters = method.getParameterTypes();
                boolean matches = true;
                for (int i = 0; i < parameters.length; i++) {
                    if (!isCompatible(parameters[i], args[i])) {
                        matches = false;
                        break;
                    }
                }
                if (matches) {
                    return method;
                }
            }
        }
        return null;
    }

    private static boolean isCompatible(Class<?> type, Object value) {
        if (value == null) {
            return !type.isPrimitive();
        }
        if (!type.isPrimitive()) {
            return type.isInstance(value);
        }
        return (type == int.class && value instanceof Integer)
                || (type == boolean.class && value instanceof Boolean)
                || (type == long.class && value instanceof Long)
                || (type == float.class && value instanceof Float)
                || (type == double.class && value instanceof Double)
                || (type == short.class && value instanceof Short)
                || (type == byte.class && value instanceof Byte)
                || (type == char.class && value instanceof Character);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = findField(target.getClass(), name);
        if (field == null) {
            throw new NoSuchFieldException(target.getClass().getName() + "." + name);
        }
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    public static final class ExportHandler implements IFluidHandler {
        private final TileEntity owner;
        private final IFluidHandler delegate;

        private ExportHandler(TileEntity owner, IFluidHandler delegate) {
            this.owner = owner;
            this.delegate = delegate;
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            return delegate.fill(resource, doFill);
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            FluidStack result = delegate.drain(resource, doDrain);
            if (doDrain && result != null) {
                onExternalDrain(owner, result.amount);
            }
            return result;
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            FluidStack result = delegate.drain(maxDrain, doDrain);
            if (doDrain && result != null) {
                onExternalDrain(owner, result.amount);
            }
            return result;
        }

        @Override
        public IFluidTankProperties[] getTankProperties() {
            return delegate.getTankProperties();
        }
    }

    private static final class LevelQueue {
        private final List<LevelBatch> batches = new ArrayList<LevelBatch>();

        private synchronized void add(int levels, int fullMb) {
            if (levels > 0 && fullMb > 0) {
                batches.add(new LevelBatch(levels, fullMb, fullMb));
            }
        }

        private synchronized void drainFromFront(int amount) {
            int remaining = amount;
            while (remaining > 0 && !batches.isEmpty()) {
                LevelBatch batch = batches.get(0);
                int taken = Math.min(remaining, batch.remainingMb);
                batch.remainingMb -= taken;
                remaining -= taken;
                if (batch.remainingMb <= 0) {
                    batches.remove(0);
                }
            }
        }

        private synchronized int completeBatches() {
            int count = 0;
            for (LevelBatch batch : batches) {
                if (!batch.isComplete()) {
                    break;
                }
                count++;
            }
            return count;
        }

        private synchronized int completeAmount() {
            int amount = 0;
            int count = completeBatches();
            for (int i = 0; i < count; i++) {
                amount += batches.get(i).fullMb;
            }
            return amount;
        }

        private synchronized int completeLevels() {
            int levels = 0;
            int count = completeBatches();
            for (int i = 0; i < count; i++) {
                levels += batches.get(i).levels;
            }
            return levels;
        }

        private synchronized void removeCompleteBatches(int count) {
            for (int i = 0; i < count && !batches.isEmpty(); i++) {
                batches.remove(0);
            }
        }
    }

    private static final class LevelBatch {
        private final int levels;
        private final int fullMb;
        private int remainingMb;

        private LevelBatch(int levels, int fullMb, int remainingMb) {
            this.levels = levels;
            this.fullMb = fullMb;
            this.remainingMb = remainingMb;
        }

        private boolean isComplete() {
            return remainingMb == fullMb;
        }
    }
}
