import com.arcanecore.compat.ffd.RawCoalDropCompat;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Runs the production conversion code without starting Minecraft. */
public final class RawCoalDropSmoke {
    public static void main(String[] args) {
        Item coalOre = new Item("minecraft");
        Item deepCoalOre = new Item("farmers_future_delight");
        Item otherOre = new Item("example");
        Item rawCoal = new Item("farmers_future_delight");
        Item bonus = new Item("example");
        OreDictionary.register("oreCoal", coalOre);
        OreDictionary.register("oreCoal", deepCoalOre);
        ItemStack ore = new ItemStack(coalOre, 1, 0);

        for (Item source : new Item[] {coalOre, deepCoalOre}) {
            for (int count = 1; count <= 4; count++) {
                List<ItemStack> drops = drops(new ItemStack(Items.COAL, count, 0));
                RawCoalDropCompat.replaceCoalDrops(new ItemStack(source, 1, 0), drops,
                        rawCoal, false);
                check(drops.size() == 1 && drops.get(0).getItem() == rawCoal
                        && drops.get(0).getCount() == count, "preserve vanilla/Fortune quantity");
            }
        }

        ItemStack extra = new ItemStack(bonus, 2, 0);
        ItemStack charcoal = new ItemStack(Items.COAL, 3, 1);
        List<ItemStack> mixed = drops(new ItemStack(Items.COAL, 2, 0), extra,
                new ItemStack(Items.COAL, 1, 0), charcoal);
        RawCoalDropCompat.replaceCoalDrops(ore, mixed, rawCoal, false);
        check(mixed.size() == 4 && mixed.get(0).getCount() == 2
                && mixed.get(2).getCount() == 1, "preserve split drop quantities");
        check(mixed.get(1) == extra && mixed.get(3) == charcoal, "preserve bonus drops/charcoal");
        ItemStack converted = mixed.get(0);
        RawCoalDropCompat.replaceCoalDrops(ore, mixed, rawCoal, false);
        check(mixed.get(0) == converted && mixed.size() == 4, "do not convert twice or duplicate");

        List<ItemStack> silk = drops(ore);
        RawCoalDropCompat.replaceCoalDrops(ore, silk, rawCoal, true);
        check(silk.size() == 1 && silk.get(0) == ore, "preserve Silk Touch ore");
        ItemStack coal = new ItemStack(Items.COAL, 1, 0);
        List<ItemStack> untouched = drops(coal);
        RawCoalDropCompat.replaceCoalDrops(ore, untouched, rawCoal, true);
        check(untouched.get(0) == coal, "Silk Touch skips all conversion");
        RawCoalDropCompat.replaceCoalDrops(new ItemStack(otherOre, 1, 0), untouched,
                rawCoal, false);
        check(untouched.get(0) == coal, "ignore non-coal ore blocks");
        RawCoalDropCompat.replaceCoalDrops(ore, untouched, null, false);
        RawCoalDropCompat.replaceCoalDrops(ore, untouched, Items.AIR, false);
        check(untouched.get(0) == coal, "preserve drops when FFD raw coal is unavailable");
        List<ItemStack> empty = drops();
        RawCoalDropCompat.replaceCoalDrops(ore, empty, rawCoal, false);
        check(empty.isEmpty(), "do not create extra drops");
        System.out.println("Raw coal drop smoke test passed");
    }

    private static List<ItemStack> drops(ItemStack... stacks) {
        return new ArrayList<>(Arrays.asList(stacks));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
