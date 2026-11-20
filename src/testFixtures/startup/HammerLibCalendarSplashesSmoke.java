import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Paths;
import java.util.Set;

/** Parses the installed calendar without loading either the downloader or its caller. */
public final class HammerLibCalendarSplashesSmoke {
    public static void main(String[] args) throws Exception {
        String helper = "com.arcanecore.compat.startup.HammerLibCalendarSplashes";
        URL[] urls = { Paths.get(args[0]).toUri().toURL(), Paths.get(args[1]).toUri().toURL() };
        try (URLClassLoader loader = new URLClassLoader(urls, HammerLibCalendarSplashesSmoke.class.getClassLoader()) {
            @Override
            protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.equals("com.zeitheron.hammercore.lib.zlib.io.IOUtils")
                        || name.equals("com.zeitheron.hammercore.client.witty.DaylengthSplashes")) {
                    throw new AssertionError("Bundled calendar must not load " + name);
                }
                if (name.equals(helper) || name.startsWith("com.zeitheron.hammercore.")) {
                    Class<?> type = findLoadedClass(name);
                    if (type == null) type = findClass(name);
                    if (resolve) resolveClass(type);
                    return type;
                }
                return super.loadClass(name, resolve);
            }
        }) {
            Object calendar = loader.loadClass(helper).getMethod("load", String.class)
                    .invoke(null, "/assets/hammercore/io/dlsplashes.json");
            if (calendar == null || !calendar.getClass().getName()
                    .equals("com.zeitheron.hammercore.lib.zlib.json.JSONObject")) {
                throw new AssertionError("Calendar must use HammerLib's JSONObject");
            }
            Set<?> dates = (Set<?>) calendar.getClass().getMethod("keySet").invoke(calendar);
            if (dates.isEmpty()) throw new AssertionError("Installed calendar entries were lost");
            for (Object date : dates) {
                if (!(date instanceof String) || !((String) date).matches("[0-9]{2}\\.[0-9]{2}")) {
                    throw new AssertionError("Invalid calendar date: " + date);
                }
            }
            System.out.println("PASS: installed HammerLib calendar parsed locally (" + dates.size()
                    + " dates), without loading IOUtils or DaylengthSplashes");
        }
    }
}
