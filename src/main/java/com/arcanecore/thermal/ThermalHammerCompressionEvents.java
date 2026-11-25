package com.arcanecore.thermal;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Server-side right-click GUI and atomic inventory compression behavior. */
public final class ThermalHammerCompressionEvents {
    private static final Container RECIPE_CONTEXT = new Container() {
        @Override
        public boolean canInteractWith(EntityPlayer playerIn) {
            return false;
        }
    };

    private ThermalHammerCompressionEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!ThermalHammerCompression.isHammer(player.getHeldItem(event.getHand()))) {
            return;
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        if (!event.getWorld().isRemote) {
            event.setCanceled(true);
            openGui(player, event.getWorld());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!ThermalHammerCompression.isHammer(player.getHeldItem(event.getHand()))
                || event.getWorld().isRemote) {
            return;
        }
        event.setCanceled(true);
        openGui(player, event.getWorld());
    }

    private static void openGui(EntityPlayer player, World world) {
        player.openGui(com.arcanecore.ArcaneCore.INSTANCE, ThermalHammerCompression.GUI_ID,
                world, 0, 0, 0);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote
                || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        ItemStack hammer = getHeldHammer(player);
        if (hammer.isEmpty()) {
            return;
        }
        int firstSlot = ThermalHammerCompression.getNextSlot(player);
        for (int offset = 0; offset < ThermalHammerCompression.SLOT_COUNT; offset++) {
            int index = (firstSlot + offset) % ThermalHammerCompression.SLOT_COUNT;
            ItemStack marked = ThermalHammerCompression.getMarkedItem(player, index);
            if (!marked.isEmpty() && countMatching(player, marked) >= 9
                    && compressOne(player, hammer, marked)) {
                ThermalHammerCompression.setNextSlot(player, index + 1);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        ThermalHammerCompression.copyMarkedItem(event.getOriginal(), event.getEntityPlayer());
    }

    private static ItemStack getHeldHammer(EntityPlayer player) {
        ItemStack main = player.getHeldItemMainhand();
        if (ThermalHammerCompression.isHammer(main)) {
            return main;
        }
        ItemStack offhand = player.getHeldItemOffhand();
        return ThermalHammerCompression.isHammer(offhand) ? offhand : ItemStack.EMPTY;
    }

    private static int countMatching(EntityPlayer player, ItemStack marked) {
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (sameIngredient(stack, marked)) {
                count += stack.getCount();
                if (count >= 9) {
                    return count;
                }
            }
        }
        return count;
    }

    private static boolean compressOne(EntityPlayerMP player, ItemStack hammer, ItemStack marked) {
        InventoryCrafting matrix = new InventoryCrafting(RECIPE_CONTEXT, 3, 3);
        for (int i = 0; i < 9; i++) {
            matrix.setInventorySlotContents(i, marked.copy());
        }

        IRecipe recipe = CraftingManager.findMatchingRecipe(matrix, player.world);
        if (recipe == null) {
            return false;
        }
        ItemStack output = recipe.getCraftingResult(matrix);
        if (output == null || output.isEmpty()
                || hasRemainders(recipe.getRemainingItems(matrix))
                || !canConsumeAndInsert(player, marked, output)) {
            return false;
        }

        consume(player, marked, 9);
        insertOutput(player, output);
        player.inventory.markDirty();
        hammer.damageItem(1, player);
        return true;
    }

    private static boolean hasRemainders(NonNullList<ItemStack> remainders) {
        if (remainders == null) {
            return false;
        }
        for (ItemStack remainder : remainders) {
            if (remainder != null && !remainder.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Simulates input removal before checking output space, so a full inventory is safe. */
    private static boolean canConsumeAndInsert(
            EntityPlayer player, ItemStack marked, ItemStack output) {
        ItemStack[] simulated = new ItemStack[player.inventory.mainInventory.size()];
        for (int i = 0; i < simulated.length; i++) {
            simulated[i] = player.inventory.mainInventory.get(i).copy();
        }

        int remainingInput = 9;
        for (int i = 0; i < simulated.length && remainingInput > 0; i++) {
            if (sameIngredient(simulated[i], marked)) {
                int removed = Math.min(remainingInput, simulated[i].getCount());
                simulated[i].shrink(removed);
                remainingInput -= removed;
            }
        }
        if (remainingInput > 0) {
            return false;
        }

        ItemStack remainingOutput = output.copy();
        for (ItemStack existing : simulated) {
            if (existing.isEmpty() || !ItemStack.areItemsEqual(existing, remainingOutput)
                    || !ItemStack.areItemStackTagsEqual(existing, remainingOutput)) {
                continue;
            }
            int limit = Math.min(existing.getMaxStackSize(), player.inventory.getInventoryStackLimit());
            int moved = Math.min(remainingOutput.getCount(), Math.max(0, limit - existing.getCount()));
            remainingOutput.shrink(moved);
            if (remainingOutput.isEmpty()) {
                return true;
            }
        }

        for (int i = 0; i < simulated.length; i++) {
            if (!simulated[i].isEmpty()) {
                continue;
            }
            int limit = Math.min(remainingOutput.getMaxStackSize(),
                    player.inventory.getInventoryStackLimit());
            remainingOutput.shrink(Math.min(remainingOutput.getCount(), limit));
            if (remainingOutput.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static void consume(EntityPlayer player, ItemStack marked, int amount) {
        for (int i = 0; i < player.inventory.mainInventory.size() && amount > 0; i++) {
            ItemStack stack = player.inventory.mainInventory.get(i);
            if (!sameIngredient(stack, marked)) {
                continue;
            }
            int removed = Math.min(amount, stack.getCount());
            stack.shrink(removed);
            amount -= removed;
            if (stack.isEmpty()) {
                player.inventory.setInventorySlotContents(i, ItemStack.EMPTY);
            } else {
                player.inventory.markDirty();
            }
        }
    }

    private static void insertOutput(EntityPlayer player, ItemStack output) {
        ItemStack remaining = output.copy();
        for (int i = 0; i < player.inventory.mainInventory.size() && !remaining.isEmpty(); i++) {
            ItemStack existing = player.inventory.mainInventory.get(i);
            if (existing.isEmpty() || !ItemStack.areItemsEqual(existing, remaining)
                    || !ItemStack.areItemStackTagsEqual(existing, remaining)) {
                continue;
            }
            int limit = Math.min(existing.getMaxStackSize(), player.inventory.getInventoryStackLimit());
            int moved = Math.min(remaining.getCount(), Math.max(0, limit - existing.getCount()));
            existing.grow(moved);
            remaining.shrink(moved);
            if (moved > 0) {
                player.inventory.markDirty();
            }
        }
        for (int i = 0; i < player.inventory.mainInventory.size() && !remaining.isEmpty(); i++) {
            if (!player.inventory.mainInventory.get(i).isEmpty()) {
                continue;
            }
            int moved = Math.min(remaining.getCount(), Math.min(remaining.getMaxStackSize(),
                    player.inventory.getInventoryStackLimit()));
            ItemStack inserted = remaining.copy();
            inserted.setCount(moved);
            player.inventory.setInventorySlotContents(i, inserted);
            remaining.shrink(moved);
        }
    }

    private static boolean sameIngredient(ItemStack candidate, ItemStack marked) {
        return candidate != null && !candidate.isEmpty() && marked != null && !marked.isEmpty()
                && ItemStack.areItemsEqual(candidate, marked)
                && ItemStack.areItemStackTagsEqual(candidate, marked);
    }
}
