import crafttweaker.CraftTweakerAPI;
import crafttweaker.CrafttweakerImplementationAPI;
import crafttweaker.runtime.ILogger;
import crafttweaker.api.item.IIngredient;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.oredict.IOreDictEntry;
import crafttweaker.api.recipes.ICraftingRecipe;
import crafttweaker.api.recipes.IRecipeManager;
import crafttweaker.zenscript.GlobalRegistry;
import stanhebben.zenscript.ZenModule;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Compiles and executes the deployed helper with the installed CraftTweaker compiler and APIs. */
public final class RawOreCraftingScriptSmoke {
    public static IOreDictEntry ingot;
    public static IItemStack piece;
    private static final List<String> errors = new ArrayList<>();
    private static Boolean result;
    private static List<ICraftingRecipe> candidates = Collections.emptyList();

    public static void record(boolean value) { result = value; }

    public static void main(String[] args) throws Exception {
        CrafttweakerImplementationAPI.logger.addLogger(proxy(ILogger.class, (object, method, values) -> {
            if (method.getName().equals("logError")) errors.add(String.valueOf(values[0]));
            return defaultValue(method.getReturnType());
        }));
        // Initialize CraftTweaker's standard globals before adding fixture inputs.
        CraftTweakerAPI.recipes = proxy(IRecipeManager.class, (object, method, values) -> {
            if (method.getName().equals("getRecipesFor")) return candidates;
            return defaultValue(method.getReturnType());
        });
        for (Class<?> type : new Class<?>[] { IIngredient.class, IItemStack.class, IOreDictEntry.class,
                ICraftingRecipe.class, IRecipeManager.class }) GlobalRegistry.registerNativeClass(type);
        GlobalRegistry.registerGlobal("ingot", GlobalRegistry.getStaticField(RawOreCraftingScriptSmoke.class, "ingot"));
        GlobalRegistry.registerGlobal("piece", GlobalRegistry.getStaticField(RawOreCraftingScriptSmoke.class, "piece"));
        GlobalRegistry.registerGlobal("record", GlobalRegistry.getStaticFunction(RawOreCraftingScriptSmoke.class, "record", boolean.class));
        if (!errors.isEmpty()) throw new AssertionError("API registration failed: " + errors);

        piece = item(1);
        ingot = proxy(IOreDictEntry.class, (object, method, values) -> defaultValue(method.getReturnType()));
        String script = new String(Files.readAllBytes(Paths.get(args[0])), StandardCharsets.UTF_8);
        int start = script.indexOf("function hasNuggetToIngotRecipe(");
        int end = script.indexOf("\nif (ZenUtils.currentLoader()", start);
        if (start < 0 || end < 0) throw new AssertionError("Cannot locate the deployed recipe helper");
        String helper = "import crafttweaker.oredict.IOreDictEntry;\nimport crafttweaker.item.IItemStack;\n"
                + script.substring(start, end) + "\nrecord(hasNuggetToIngotRecipe(ingot, piece));\n";
        // The previous version must fail in this same real compiler, so the test catches its regression.
        try {
            ZenModule bad = compile(helper.replace("isNull(input)", "input == null"), "raw_ore_invalid.zs");
            bad.getMain().run();
        } catch (VerifyError expected) { }
        if (errors.stream().noneMatch(message -> message.contains("operator not supported"))) {
            throw new AssertionError("The fixture did not reproduce the actual CrT compile error: " + errors);
        }
        errors.clear();
        ZenModule fixed = compile(helper, "raw_ore_fixed.zs");
        if (!errors.isEmpty()) throw new AssertionError("Fixed script did not compile: " + errors);
        Runnable main = fixed.getMain();
        IIngredient matching = ingredient(true);
        IIngredient different = ingredient(false);
        IIngredient[] nine = new IIngredient[9]; Arrays.fill(nine, matching);
        check(main, false);
        check(main, true, recipe(false, 1, nine, null));
        check(main, true, recipe(true, 1, nine, new IIngredient[][] {
                {matching, matching, matching}, {matching, matching, matching}, {matching, matching, matching}}));
        check(main, false, recipe(false, 2, nine, null));
        IIngredient[] eight = Arrays.copyOf(nine, 8);
        check(main, false, recipe(false, 1, eight, null));
        IIngredient[] wrong = nine.clone(); wrong[5] = different;
        check(main, false, recipe(false, 1, wrong, null));
        IIngredient[] empty = nine.clone(); empty[5] = null;
        check(main, false, recipe(false, 1, empty, null));
        check(main, false, recipe(true, 1, nine, new IIngredient[][] {nine}));
        check(main, true, recipe(false, 1, wrong, null), recipe(false, 1, nine, null));
        if (!errors.isEmpty()) throw new AssertionError("Runtime script errors: " + errors);
        System.out.println("PASS: reproduced old CrT failure; fixed deployed helper compiled and executed for missing, shaped/shapeless, alternate-output, wrong-amount, wrong-input, null-input and invalid-grid cases");
    }

    private static ZenModule compile(String source, String name) throws Exception {
        ZenModule.classes.clear();
        ZenModule.loadedClasses.clear();
        return ZenModule.compileScriptString(source, name, GlobalRegistry.getEnvironment(),
                RawOreCraftingScriptSmoke.class.getClassLoader());
    }

    private static void check(Runnable main, boolean expected, ICraftingRecipe... recipes) {
        candidates = Arrays.asList(recipes); result = null; main.run();
        if (result == null || result != expected) throw new AssertionError("Expected " + expected + " but received " + result);
    }

    private static ICraftingRecipe recipe(boolean shaped, int amount, IIngredient[] inputs, IIngredient[][] grid) {
        return proxy(ICraftingRecipe.class, (object, method, values) -> {
            switch (method.getName()) {
                case "getOutput": return item(amount);
                case "getIngredients1D": return inputs;
                case "getIngredients2D": return grid;
                case "isShaped": return shaped;
                default: return defaultValue(method.getReturnType());
            }
        });
    }

    private static IItemStack item(int amount) {
        return proxy(IItemStack.class, (object, method, values) -> method.getName().equals("getAmount")
                ? amount : defaultValue(method.getReturnType()));
    }

    private static IIngredient ingredient(boolean matches) {
        return proxy(IIngredient.class, (object, method, values) -> method.getName().equals("matches")
                ? matches : defaultValue(method.getReturnType()));
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0F;
        if (type == double.class) return 0D;
        return null;
    }
}
