import com.arcanecore.compat.ffd.RawCoalDropCompat;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Exercises the production drop policy without starting Minecraft. */
public final class RawCoalDropSmoke {
    private static final Item RAW = new Item("farmers_future_delight:raw_coal");
    private static final Item BITUMINOUS = new Item("arcane_core:bituminous_coal");

    public static void main(String[] args) {
        Item vanilla = ore("minecraft:coal_ore");
        Item ffd = ore("farmers_future_delight:deepslate_coal_ore");
        Item caves = ore("cavesnotcliffs:deepslate_coal_ore");
        Item otherCoal = ore("example:coal_ore");
        Item bonus = new Item("example:bonus");
        for (int count = 1; count <= 8; count++) {
            FixedRoll random = new FixedRoll(3);
            List<ItemStack> drops = drops(new ItemStack(Items.COAL, count, 0));
            replace(vanilla, drops, false, random);
            check(drops.get(0).getItem() == BITUMINOUS && drops.get(0).getCount() == count,
                    "vanilla ore always yields bituminous coal with its Fortune count");
            check(random.calls == 0, "vanilla replacement has no random failure chance");
        }
        for (Item deep : new Item[] {ffd, caves}) {
            int rawOutcomes = 0;
            int bituminousOutcomes = 0;
            for (int outcome = 0; outcome < 4; outcome++) {
                Item expected = outcome < 3 ? RAW : BITUMINOUS;
                if (expected == RAW) rawOutcomes++; else bituminousOutcomes++;
                for (int count = 1; count <= 8; count++) {
                    FixedRoll random = new FixedRoll(outcome);
                    ItemStack extra = new ItemStack(bonus, 2, 0);
                    ItemStack charcoal = new ItemStack(Items.COAL, 3, 1);
                    List<ItemStack> drops = drops(new ItemStack(Items.COAL, count, 0),
                            extra, new ItemStack(RAW, 2, 0), charcoal);
                    replace(deep, drops, false, random);
                    check(drops.size() == 4 && drops.get(0).getItem() == expected
                            && drops.get(0).getCount() == count && drops.get(2).getItem() == expected
                            && drops.get(2).getCount() == 2, "preserve split/Fortune counts and FFD-converted raw coal");
                    check(random.calls == 1, "one weighted choice per ore, not per dropped item");
                    check(drops.get(1) == extra && drops.get(3) == charcoal, "preserve bonuses and charcoal");
                }
            }
            check(rawOutcomes == 3 && bituminousOutcomes == 1, "exact 3:1 outcome weights");
        }
        for (Item source : new Item[] {vanilla, ffd}) {
            ItemStack oreDrop = new ItemStack(source, 1, 0);
            List<ItemStack> silk = drops(oreDrop);
            FixedRoll random = new FixedRoll(0);
            replace(source, silk, true, random);
            check(silk.size() == 1 && silk.get(0) == oreDrop && random.calls == 0, "preserve Silk Touch");
        }
        FixedRoll unused = new FixedRoll(0);
        List<ItemStack> other = drops(new ItemStack(Items.COAL, 4, 0));
        replace(otherCoal, other, false, unused);
        check(other.get(0).getItem() == RAW && other.get(0).getCount() == 4, "preserve other coal ore behavior");
        ItemStack coal = new ItemStack(Items.COAL, 2, 0);
        List<ItemStack> untouched = drops(coal);
        replace(new Item("example:stone"), untouched, false, unused);
        check(untouched.get(0) == coal, "ignore unrelated ore");
        RawCoalDropCompat.replaceCoalDrops(new ItemStack(ffd, 1, 0), untouched, null, BITUMINOUS, false, unused);
        RawCoalDropCompat.replaceCoalDrops(new ItemStack(ffd, 1, 0), untouched, RAW, Items.AIR, false, unused);
        RawCoalDropCompat.replaceCoalDrops(new ItemStack(vanilla, 1, 0), untouched, RAW, null, false, unused);
        check(untouched.get(0) == coal, "missing replacement items must not delete drops");
        RawCoalDropCompat.replaceCoalDrops(new ItemStack(vanilla, 1, 0), untouched, null, BITUMINOUS, false, unused);
        check(untouched.get(0).getItem() == BITUMINOUS, "vanilla replacement works without optional FFD");
        List<ItemStack> empty = drops();
        replace(ffd, empty, false, unused);
        check(empty.isEmpty() && unused.calls == 0, "no invented drops or wasted random rolls");
        System.out.println("Coal drops passed: vanilla guaranteed; deep 3:1; Fortune and Silk Touch preserved");
    }
    private static Item ore(String id) {
        Item item = new Item(id);
        OreDictionary.register("oreCoal", item);
        return item;
    }
    private static void replace(Item ore, List<ItemStack> drops, boolean silk, Random random) {
        RawCoalDropCompat.replaceCoalDrops(new ItemStack(ore, 1, 0), drops, RAW, BITUMINOUS, silk, random);
    }
    private static List<ItemStack> drops(ItemStack... stacks) {
        return new ArrayList<>(Arrays.asList(stacks));
    }
    private static final class FixedRoll extends Random {
        private final int outcome;
        private int calls;
        private FixedRoll(int outcome) { this.outcome = outcome; }
        @Override public int nextInt(int bound) {
            check(bound == 4, "four equally likely outcomes");
            calls++;
            return outcome;
        }
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
