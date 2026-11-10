import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loads migrated definitions with the installed FFD parser, without starting Minecraft. */
public final class FfdConfigSmoke {
    private static void check(String className, File root, String... expected) throws Exception {
        Class<?> type = Class.forName(className);
        type.getMethod("load", File.class).invoke(null, root);
        List<?> entries = (List<?>) type.getMethod("entries").invoke(null);
        Set<String> actual = new HashSet<>();
        for (Object entry : entries) {
            Method material = entry.getClass().getMethod("material");
            actual.add((String) material.invoke(entry));
        }
        Set<String> wanted = new HashSet<>(Arrays.asList(expected));
        if (entries.size() != wanted.size() || !actual.equals(wanted)) {
            throw new AssertionError(className + ": expected " + wanted + ", got " + actual);
        }
        System.out.println(className + ": " + actual.size() + " definitions loaded");
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        check("xy177.farmersfuturedelight.common.registry.FFDCustomDeepslateOres", root,
                "amber", "boron", "cinnabar", "fluorite", "lead", "lithium",
                "magnesium", "thorium", "tin", "uranium");
        try {
            Class.forName("net.minecraft.init.Bootstrap").getMethod("func_151354_b").invoke(null);
        } catch (InvocationTargetException error) {
            // This standalone process has no Forge access-transformer; vanilla's
            // registries are initialized before the final Forge snapshot step.
            if (!(error.getCause() instanceof IllegalAccessError)
                    || !String.valueOf(error.getCause().getMessage()).contains("ObjectIntIdentityMap")) {
                throw error;
            }
        }
        check("xy177.farmersfuturedelight.common.registry.FFDCustomRawOres", root,
                "amber", "fluorite", "astral_starmetal", "zracohlium", "gravitonium");
        Class<?> rawOres = Class.forName(
                "xy177.farmersfuturedelight.common.registry.FFDCustomRawOres");
        checkColor(rawOres, "astral_starmetal", 0x0050b5);
        checkColor(rawOres, "zracohlium", 0x2d311e);
        checkColor(rawOres, "gravitonium", 0x092b06);
    }

    private static void checkColor(Class<?> rawOres, String material, int expected)
            throws Exception {
        Object entry = rawOres.getMethod("get", String.class).invoke(null, material);
        boolean configured = (Boolean) entry.getClass().getMethod("hasConfiguredColor").invoke(entry);
        int color = (Integer) entry.getClass().getMethod("tintColor").invoke(entry);
        if (!configured || color != expected) {
            throw new AssertionError(material + ": expected fixed color "
                    + Integer.toHexString(expected) + ", got " + Integer.toHexString(color));
        }
    }
}
