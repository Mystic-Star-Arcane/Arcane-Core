import com.arcanecore.compat.startup.RegistrationSnapshotCache;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public final class RegistrationSnapshotCacheSmoke {
    public static void main(String[] args) {
        RegistrationSnapshotCache<Object, Object, List<String>> cache =
                new RegistrationSnapshotCache<>(ArrayList::new);
        Object tool = new String("tool");
        Object tab = new String("tab");
        AtomicInteger calls = new AtomicInteger();
        Supplier<List<List<String>>> enumerate = () -> {
            calls.incrementAndGet();
            return new ArrayList<>(Collections.singletonList(new ArrayList<>(Arrays.asList("material", "tag"))));
        };
        List<List<String>> first = cache.get(tool, tab, enumerate);
        first.get(0).set(0, "changed by blacklist consumer");
        first.clear();
        for (int i = 0; i < 50; i++) {
            List<List<String>> repeated = cache.get(tool, tab, enumerate);
            check(repeated.get(0).equals(Arrays.asList("material", "tag")), "cached contents were modified");
            repeated.get(0).clear();
        }
        check(calls.get() == 1, "same tool/context was enumerated more than once");
        cache.get(new String("tool"), tab, enumerate);
        cache.get(tool, new String("tab"), enumerate);
        check(calls.get() == 3, "distinct item/tab identities collided");
        cache.get(tool, null, enumerate);
        cache.get(tool, null, enumerate);
        check(calls.get() == 4, "null context was not cached");
        new RegistrationSnapshotCache<Object, Object, List<String>>(ArrayList::new).get(tool, tab, enumerate);
        check(calls.get() == 5, "new registration reused old state");
        RegistrationSnapshotCache<Object, Object, String> empty = new RegistrationSnapshotCache<>(value -> value);
        AtomicInteger emptyCalls = new AtomicInteger();
        Supplier<List<String>> noItems = () -> { emptyCalls.incrementAndGet(); return Collections.emptyList(); };
        empty.get(tool, tab, noItems);
        empty.get(tool, tab, noItems);
        check(emptyCalls.get() == 1, "empty enumeration was repeated");
        System.out.println("PASS: registration snapshots isolate item/tab identities, mutable results and later registrations");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
