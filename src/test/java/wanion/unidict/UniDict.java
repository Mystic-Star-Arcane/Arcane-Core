package wanion.unidict;

import net.minecraft.item.ItemStack;

import java.util.function.Function;

/** API fixture only: never included in the mod JAR. */
public final class UniDict {
    public static Function<ItemStack, ItemStack> resolver = stack -> stack;
    public static int calls;
    private static final Handler HANDLER = new Handler();

    public static Handler getResourceHandler() {
        return HANDLER;
    }

    public static final class Handler {
        public ItemStack getMainItemStack(ItemStack stack) {
            calls++;
            return resolver.apply(stack);
        }
    }
}
