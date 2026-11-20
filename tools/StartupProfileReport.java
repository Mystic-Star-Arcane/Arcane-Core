import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads recordings directly so a large JSON expansion is not needed. Requires JDK 17+. */
public final class StartupProfileReport {
    public static void main(String[] args) throws Exception {
        Instant from = args.length > 1 ? Instant.parse(args[1]) : Instant.MIN;
        Instant until = args.length > 2 ? Instant.parse(args[2]) : Instant.MAX;
        Map<String, Long> leaves = new HashMap<>();
        Map<String, Long> inclusive = new HashMap<>();
        Map<String, Long> callers = new HashMap<>();
        Map<String, Long> threads = new HashMap<>();
        Map<String, Long> waits = new HashMap<>();
        Map<String, Long> waitStacks = new HashMap<>();
        Map<String, Long> allocations = new HashMap<>();
        Map<String, Long> metadataErrors = new HashMap<>();
        Instant first = null;
        Instant last = null;
        long mainSamples = 0;
        try (RecordingFile recording = new RecordingFile(Path.of(args[0]))) {
            while (recording.hasMoreEvents()) {
                RecordedEvent event = recording.readEvent();
                Instant at = event.getStartTime();
                if (at.isBefore(from) || !at.isBefore(until)) continue;
                if (first == null || at.isBefore(first)) first = at;
                if (last == null || at.isAfter(last)) last = at;
                String type = event.getEventType().getName();
                if (type.equals("jdk.ExecutionSample") || type.equals("jdk.NativeMethodSample")) {
                    RecordedThread thread = event.getThread("sampledThread");
                    String name = thread == null ? "unknown" : thread.getJavaName();
                    add(threads, name + " " + type, 1);
                    if (!name.equals("Client thread") && !name.equals("main")) continue;
                    List<String> stack = stack(event.getStackTrace());
                    if (stack.isEmpty()) continue;
                    mainSamples++;
                    add(leaves, stack.get(0), 1);
                    Set<String> visited = new HashSet<>();
                    for (String symbol : stack) if (visited.add(symbol)) add(inclusive, symbol, 1);
                    add(callers, String.join(" <- ", stack.subList(0, Math.min(7, stack.size()))), 1);
                } else if (type.equals("jdk.GCPhasePause")) {
                    add(waits, type, event.getDuration().toNanos());
                } else if (type.equals("jdk.JavaExceptionThrow")) {
                    List<String> stack = stack(event.getStackTrace());
                    if (stack.stream().anyMatch(symbol -> symbol.startsWith("team.chisel.ctm.client.util.ResourceUtil.getMetadata"))) {
                        String message = String.valueOf(event.getString("message"));
                        add(metadataErrors, event.getClass("thrownClass").getName() + " " + message.substring(0, Math.min(180, message.length())), 1);
                    }
                } else if (type.equals("jdk.ObjectAllocationSample")) {
                    RecordedThread thread = event.getThread();
                    if (thread == null || (!thread.getJavaName().equals("Client thread") && !thread.getJavaName().equals("main"))) continue;
                    List<String> stack = stack(event.getStackTrace());
                    if (!stack.isEmpty()) add(allocations, String.join(" <- ", stack.subList(0, Math.min(5, stack.size()))), event.getLong("weight"));
                } else if (Set.of("jdk.ThreadPark", "jdk.ThreadSleep", "jdk.JavaMonitorEnter",
                        "jdk.JavaMonitorWait", "jdk.FileRead", "jdk.SocketRead").contains(type)) {
                    RecordedThread thread = event.getThread();
                    if (thread == null || (!thread.getJavaName().equals("Client thread") && !thread.getJavaName().equals("main"))) continue;
                    add(waits, thread.getJavaName() + " " + type, event.getDuration().toNanos());
                    List<String> stack = stack(event.getStackTrace());
                    add(waitStacks, type + " " + String.join(" <- ", stack.subList(0, Math.min(7, stack.size()))), event.getDuration().toNanos());
                }
            }
        }
        System.out.println("Window: " + first + " through " + last + "; main/client samples=" + mainSamples);
        print("Main/client leaf sample counts", leaves, 20, 1);
        print("Main/client inclusive sample counts (overlap; not elapsed time)", inclusive, 45, 1);
        Map<String, Long> application = new HashMap<>(inclusive);
        application.keySet().removeIf(name -> name.startsWith("java.") || name.startsWith("jdk.")
                || name.startsWith("sun.") || name.startsWith("com.google.") || name.startsWith("it.unimi.")
                || name.startsWith("net.minecraftforge.fml.common.LoadController.")
                || name.startsWith("net.minecraftforge.fml.common.FMLModContainer.")
                || name.startsWith("top.outlands.") || name.startsWith("com.cleanroommc.relauncher.")
                || name.startsWith("net.minecraft.client.Minecraft.") || name.startsWith("net.minecraft.client.main.Main."));
        print("Application-inclusive sample counts", application, 55, 1);
        print("Main/client sampled call paths", callers, 16, 1);
        print("Main/client recorded waits and GC (milliseconds)", waits, 12, 1_000_000);
        print("Wait paths (milliseconds)", waitStacks, 10, 1_000_000);
        print("Main/client sampled allocations (estimated MiB)", allocations, 10, 1024 * 1024);
        print("Recorded CTM metadata exceptions", metadataErrors, 20, 1);
        print("Sampled threads", threads, 15, 1);
    }

    private static List<String> stack(RecordedStackTrace trace) {
        List<String> stack = new ArrayList<>();
        if (trace != null) for (RecordedFrame frame : trace.getFrames()) {
            stack.add(frame.getMethod().getType().getName() + "." + frame.getMethod().getName() + ":" + frame.getLineNumber());
        }
        return stack;
    }

    private static void add(Map<String, Long> values, String key, long value) {
        values.merge(key, value, Long::sum);
    }

    private static void print(String title, Map<String, Long> values, int count, long divisor) {
        System.out.println("\n" + title);
        values.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(count)
                .forEach(entry -> System.out.printf("%10.3f %s%n", entry.getValue() / (double) divisor, entry.getKey()));
    }
}
