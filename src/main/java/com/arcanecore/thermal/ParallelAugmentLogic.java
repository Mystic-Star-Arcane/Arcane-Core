package com.arcanecore.thermal;
import com.arcanecore.item.ItemParallelAugment;
import cofh.api.core.IAugmentable;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
public final class ParallelAugmentLogic {
    private ParallelAugmentLogic() { }
    public static boolean isParallel(ItemStack s){return !s.isEmpty()&&s.getItem() instanceof ItemParallelAugment;}
    public static int getTier(ItemStack s){return isParallel(s)?((ItemParallelAugment)s.getItem()).getTier():0;}
    public static boolean canInstall(IAugmentable tile, int tier) {
        if (tier < 1 || !ReceptionCoilLogic.isMachinePowerCompatible(tile)) {
            return false;
        }
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (isParallel(stack)) {
                return false;
            }
        }
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static int getAdditionalParallel(IAugmentable tile) {
        for (ItemStack stack : tile.getAugmentSlots()) {
            if (isParallel(stack)) {
                return Math.max(0, ((ItemParallelAugment) stack.getItem())
                        .getDefinition().parallel);
            }
        }
        return 0;
    }

    public static boolean isAllowedParallelSlot(IAugmentable tile, int slot) {
        ItemStack[] slots = tile.getAugmentSlots();
        if (slot < 0 || slot >= slots.length || !isParallel(slots[slot])) {
            return true;
        }
        for (int index = 0; index < slots.length; index++) {
            if (index != slot && isParallel(slots[index])) {
                return false;
            }
        }
        return true;
    }

    /** Keeps only one actual parallel card in a machine. */
    public static void removeExtraParallelAugments(IAugmentable tile) {
        boolean found = false;
        ItemStack[] slots = tile.getAugmentSlots();
        for (int index = 0; index < slots.length; index++) {
            if (!isParallel(slots[index])) {
                continue;
            }
            if (!found) {
                found = true;
                if (slots[index].getCount() > 1) {
                    slots[index].setCount(1);
                }
            } else {
                slots[index] = ItemStack.EMPTY;
            }
        }
    }
    public static int getParallelFactor(IAugmentable tile){long n=(long)getAdditionalParallel(tile)+1;return n>=Integer.MAX_VALUE?Integer.MAX_VALUE:(int)n;}
    public static int scale(int value,int factor){if(value<=0||factor<=0)return 0;long n=(long)value*factor;return n>=Integer.MAX_VALUE?Integer.MAX_VALUE:(int)n;}
    public static final class Snapshot {
        private final ItemStack[] beforeItems; private final FluidStack[] beforeFluids;
        private Snapshot(ItemStack[] i,FluidStack[] f){beforeItems=i;beforeFluids=f;}
        public static Snapshot capture(Object tile){return new Snapshot(items(tile),fluids(tile));}
        public void apply(Object tile,int requested){if(requested<=1)return;ItemStack[] ai=items(tile);FluidStack[] af=fluids(tile);int factor=Math.max(1,requested);factor=limitItems(factor,ai);factor=limitFluids(factor,af);if(factor<=1)return;applyItems(tile,ai,factor);applyFluids(tile,af,factor);}
        private int limitItems(int f,ItemStack[] a){if(beforeItems==null||a==null)return f;for(int i=0;i<beforeItems.length;i++){int c=consumed(beforeItems[i],a[i]);if(c>0)f=Math.min(f,Math.max(1,beforeItems[i].getCount()/c));}return f;}
        private int limitFluids(int f,FluidStack[] a){if(beforeFluids==null||a==null)return f;for(int i=0;i<beforeFluids.length;i++){int c=consumedFluid(beforeFluids[i],a[i]);if(c>0)f=Math.min(f,Math.max(1,beforeFluids[i].amount/c));}return f;}
        private void applyItems(Object tile,ItemStack[] after,int f){if(!(tile instanceof IInventory)||beforeItems==null||after==null)return;IInventory inv=(IInventory)tile;for(int i=0;i<beforeItems.length;i++){int c=consumed(beforeItems[i],after[i]);if(c>0&&same(beforeItems[i],after[i])){ItemStack cur=inv.getStackInSlot(i);if(same(cur,after[i])){cur.shrink(mul(c,f-1));inv.setInventorySlotContents(i,cur);}}int p=produced(beforeItems[i],after[i]);if(p>0)add(inv,i,after[i],mul(p,f-1));}}
        private void applyFluids(Object tile,FluidStack[] after,int f){if(beforeFluids==null||after==null)return;for(int i=0;i<beforeFluids.length;i++){int c=consumedFluid(beforeFluids[i],after[i]);if(c>0&&sameFluid(beforeFluids[i],after[i])){FluidStack x=beforeFluids[i].copy();x.amount=mul(c,f-1);invoke(tile,"drain",x);}int p=producedFluid(beforeFluids[i],after[i]);if(p>0){FluidStack x=after[i].copy();x.amount=mul(p,f-1);invoke(tile,"fill",x);}}}
        private static ItemStack[] items(Object tile){if(!(tile instanceof IInventory))return null;IInventory inv=(IInventory)tile;ItemStack[] a=new ItemStack[inv.getSizeInventory()];for(int i=0;i<a.length;i++){ItemStack s=inv.getStackInSlot(i);a[i]=s.isEmpty()?ItemStack.EMPTY:s.copy();}return a;}
        private static FluidStack[] fluids(Object tile){try{Method m=find(tile.getClass(),"getTankProperties");if(m==null)return null;m.setAccessible(true);Object ps=m.invoke(tile);if(ps==null||!ps.getClass().isArray())return null;FluidStack[] a=new FluidStack[Array.getLength(ps)];for(int i=0;i<a.length;i++){Object p=Array.get(ps,i);if(p!=null){Method c=find(p.getClass(),"getContents");if(c!=null){c.setAccessible(true);Object x=c.invoke(p);if(x instanceof FluidStack)a[i]=((FluidStack)x).copy();}}}return a;}catch(Exception e){return null;}}
        private static void add(IInventory inv,int i,ItemStack t,int amount){if(amount<=0||t==null||t.isEmpty())return;ItemStack c=inv.getStackInSlot(i);if(!c.isEmpty()&&!same(c,t))return;int limit=Math.min(inv.getInventoryStackLimit(),t.getMaxStackSize());int old=c.isEmpty()?0:c.getCount();int add=Math.min(amount,Math.max(0,limit-old));if(add<=0)return;if(c.isEmpty()){ItemStack x=t.copy();x.setCount(add);inv.setInventorySlotContents(i,x);}else{c.grow(add);inv.setInventorySlotContents(i,c);}}
        private static int consumed(ItemStack b,ItemStack a){if(b==null||b.isEmpty())return 0;if(a==null||a.isEmpty())return b.getCount();return same(b,a)&&a.getCount()<b.getCount()?b.getCount()-a.getCount():0;}
        private static int produced(ItemStack b,ItemStack a){if(a==null||a.isEmpty())return 0;if(b==null||b.isEmpty())return a.getCount();return same(b,a)&&a.getCount()>b.getCount()?a.getCount()-b.getCount():0;}
        private static boolean same(ItemStack a,ItemStack b){return a!=null&&b!=null&&!a.isEmpty()&&!b.isEmpty()&&a.isItemEqual(b)&&ItemStack.areItemStackTagsEqual(a,b);}
        private static int consumedFluid(FluidStack b,FluidStack a){if(b==null)return 0;if(a==null||!b.isFluidEqual(a))return b.amount;return a.amount<b.amount?b.amount-a.amount:0;}
        private static int producedFluid(FluidStack b,FluidStack a){if(a==null)return 0;if(b==null||!b.isFluidEqual(a))return a.amount;return a.amount>b.amount?a.amount-b.amount:0;}
        private static boolean sameFluid(FluidStack a,FluidStack b){return a!=null&&b!=null&&a.isFluidEqual(b);}
        private static void invoke(Object tile,String name,FluidStack s){try{Method m=find(tile.getClass(),name,FluidStack.class,boolean.class);if(m!=null){m.setAccessible(true);m.invoke(tile,s,true);}}catch(Exception e){}}
        private static Method find(Class<?> t,String n,Class<?>...p){for(Class<?> c=t;c!=null;c=c.getSuperclass())try{return c.getDeclaredMethod(n,p);}catch(NoSuchMethodException e){}return null;}
        private static int mul(int a,int b){if(a<=0||b<=0)return 0;long n=(long)a*b;return n>=Integer.MAX_VALUE?Integer.MAX_VALUE:(int)n;}
    }
}
