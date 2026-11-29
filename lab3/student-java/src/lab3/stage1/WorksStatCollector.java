package lab3.stage1;

import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public abstract class WorksStatCollector implements WorkStats {

    protected final Map<String, LongAdder> nanosPerThread = new ConcurrentHashMap<>();
    protected volatile boolean trackWork;

    @Override
    public void setTrackWork(boolean track) {
        trackWork = track;
    }

    @Override
    public void resetWorkStats() {
        nanosPerThread.clear();
    }

    @Override
    public Map<String, Long> workPerThread() {
        var result = new TreeMap<String, Long>(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        nanosPerThread.forEach((thread, nanos) -> result.put(thread, nanos.sum()));
        return result;
    }

    protected void addWork(long startNanos) {
        if (!trackWork) {
            return;
        }
        nanosPerThread.computeIfAbsent(Thread.currentThread().getName(), k -> new LongAdder())
                .add(System.nanoTime() - startNanos);
    }
}
