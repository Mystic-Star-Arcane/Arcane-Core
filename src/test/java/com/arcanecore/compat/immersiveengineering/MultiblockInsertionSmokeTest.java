package com.arcanecore.compat.immersiveengineering;

import appeng.api.config.FuzzyMode;
import appeng.util.InventoryAdaptor;
import appeng.util.inv.IInventoryDestination;
import appeng.util.inv.ItemSlot;
import blusunrize.immersiveengineering.common.blocks.TileEntityMultiblockPart;
import blusunrize.immersiveengineering.common.blocks.stone.TileEntityBlastFurnace;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import java.util.Collections;
import java.util.Iterator;

/** Standalone regression test: Minecraft registries only, no client, server, or world. */
public final class MultiblockInsertionSmokeTest {
    public static void main(String[] args) {
        Bootstrap.register();
        OutputAdaptor output = new OutputAdaptor();
        check(ImmersiveMultiblockInsertion.wrap(null, output) == output, "null tile unchanged");
        check(ImmersiveMultiblockInsertion.wrap(new TileEntity() {}, output) == output, "unrelated tile unchanged");

        NativeMachine master = new NativeMachine();
        NativeMachine part = new NativeMachine();
        part.controller = master;
        InventoryAdaptor input = ImmersiveMultiblockInsertion.wrap(part, output);
        check(input != output && input.hasSlots(), "dummy/output position accepts input");
        ItemStack material = new ItemStack(Items.IRON_INGOT, 12);
        check(input.simulateAdd(material).isEmpty(), "simulation accepts");
        check(master.inputHandler.getStackInSlot(0).isEmpty() && material.getCount() == 12
                && master.dirtyCount == 0, "simulation never changes items or saves");
        check(input.addItems(material).isEmpty(), "actual insert accepts");
        check(master.inputHandler.getStackInSlot(0).getCount() == 12
                && part.inputHandler.getStackInSlot(0).isEmpty(), "insert reaches master only");
        check(master.dirtyCount > 0 && output.insertions == 0, "master saved, output not used as input");
        check(input.addItems(new ItemStack(Items.IRON_INGOT, 60)).getCount() == 8, "capacity and remainder preserved");
        check(input.addItems(new ItemStack(Items.COAL, 3)).isEmpty()
                && master.additiveHandler.getStackInSlot(0).getCount() == 3, "additional input handlers combined");
        check(input.addItems(new ItemStack(Items.DIAMOND)).getCount() == 1, "native item filter preserved");
        check(input.containsItems(), "blocking mode sees master inputs");

        check(input.removeItems(1, ItemStack.EMPTY, null).getItem() == Items.GOLD_INGOT, "original output extraction");
        check(input.simulateRemove(1, ItemStack.EMPTY, null).getItem() == Items.GOLD_INGOT, "original output simulation");
        check(input.removeSimilarItems(1, ItemStack.EMPTY, FuzzyMode.IGNORE_ALL, null).getItem() == Items.GOLD_INGOT,
                "original fuzzy extraction");
        check(input.simulateSimilarRemove(1, ItemStack.EMPTY, FuzzyMode.IGNORE_ALL, null).getItem() == Items.GOLD_INGOT,
                "original fuzzy simulation");
        check(input.iterator() == output.items, "enumeration stays on original port");

        InventoryAdaptor noOutput = ImmersiveMultiblockInsertion.wrap(part, null);
        check(noOutput.removeItems(64, ItemStack.EMPTY, null).isEmpty()
                && !noOutput.iterator().hasNext(), "no new extraction port exposed");
        part.formed = false;
        check(input.addItems(material).getCount() == material.getCount(), "cached adaptor rejects dismantled part");
        check(ImmersiveMultiblockInsertion.wrap(part, output) == output, "unformed structure unchanged");
        part.formed = true;
        part.controller = new NativeMachine();
        check(input.addItems(material).getCount() == material.getCount(), "cached adaptor rejects changed controller");
        part.controller = master;
        master.invalidate();
        check(input.addItems(material).getCount() == material.getCount(), "cached adaptor rejects invalid controller");

        QueueMachine queue = new QueueMachine();
        InventoryAdaptor queued = ImmersiveMultiblockInsertion.wrap(queue, null);
        queued.simulateAdd(new ItemStack(Items.IRON_INGOT, 6));
        check(queue.queued == 0, "queue simulation does not enqueue");
        queued.addItems(new ItemStack(Items.IRON_INGOT, 6));
        check(queue.queued == 6, "queue-backed machines use native handler");

        TileEntityBlastFurnace furnace = new TileEntityBlastFurnace();
        InventoryAdaptor fallback = ImmersiveMultiblockInsertion.wrap(furnace, null);
        fallback.simulateAdd(new ItemStack(Items.IRON_INGOT, 64));
        check(furnace.getInventory().get(0).isEmpty(), "fallback simulation does not mutate");
        fallback.addItems(new ItemStack(Items.IRON_INGOT, 64));
        fallback.addItems(new ItemStack(Items.IRON_INGOT, 64));
        check(!fallback.addItems(new ItemStack(Items.IRON_INGOT)).isEmpty(), "fallback inputs full");
        check(furnace.getInventory().get(2).isEmpty() && furnace.getInventory().get(3).isEmpty(),
                "fallback never inserts into output or slag slots");
        check(furnace.dirtyCount == 2, "fallback successful mutations saved once");
        System.out.println("Multiblock insertion, simulation, output isolation, queue routing and stale guards passed.");
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }

    public static final class NativeMachine extends TileEntityMultiblockPart {
        private final IItemHandler inputHandler = new FilteredHandler(Items.IRON_INGOT);
        private final IItemHandler additiveHandler = new FilteredHandler(Items.COAL);
    }

    private static final class FilteredHandler extends ItemStackHandler {
        private final Item accepted;

        private FilteredHandler(Item accepted) {
            super(1);
            this.accepted = accepted;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack.getItem() == accepted ? super.insertItem(slot, stack, simulate) : stack;
        }
    }

    public static final class QueueMachine extends TileEntityMultiblockPart {
        private int queued;
        private final IItemHandler insertionHandler = new ItemStackHandler(1) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!simulate) {
                    queued += stack.getCount();
                }
                return ItemStack.EMPTY;
            }
        };
    }

    private static final class OutputAdaptor extends InventoryAdaptor {
        private int insertions;
        private final Iterator<ItemSlot> items = Collections.<ItemSlot>emptyList().iterator();

        @Override
        public ItemStack removeItems(int amount, ItemStack filter, IInventoryDestination destination) {
            return new ItemStack(Items.GOLD_INGOT);
        }

        @Override
        public ItemStack simulateRemove(int amount, ItemStack filter, IInventoryDestination destination) {
            return new ItemStack(Items.GOLD_INGOT);
        }

        @Override
        public ItemStack removeSimilarItems(int amount, ItemStack filter, FuzzyMode mode, IInventoryDestination destination) {
            return new ItemStack(Items.GOLD_INGOT);
        }

        @Override
        public ItemStack simulateSimilarRemove(int amount, ItemStack filter, FuzzyMode mode, IInventoryDestination destination) {
            return new ItemStack(Items.GOLD_INGOT);
        }

        @Override
        public ItemStack addItems(ItemStack stack) {
            insertions++;
            return stack;
        }

        @Override
        public ItemStack simulateAdd(ItemStack stack) {
            insertions++;
            return stack;
        }

        @Override
        public boolean containsItems() {
            return true;
        }

        @Override
        public boolean hasSlots() {
            return true;
        }

        @Override
        public Iterator<ItemSlot> iterator() {
            return items;
        }
    }
}
