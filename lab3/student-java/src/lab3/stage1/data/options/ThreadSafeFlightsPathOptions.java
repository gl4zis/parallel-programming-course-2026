package lab3.stage1.data.options;

import lab3.stage1.data.FlightsPath;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.ReentrantLock;

public class ThreadSafeFlightsPathOptions implements FPOptions {

    private final int capacity;
    private final TreeSet<FlightsPath> options = new TreeSet<>();
    private final LongAdder count = new LongAdder();
    private volatile int worstPrice = Integer.MAX_VALUE;
    private final ReentrantLock optionsLock = new ReentrantLock();

    public ThreadSafeFlightsPathOptions(int capacity) {
        this.capacity = capacity;
    }

    @Override
    public boolean mayAccept(int price) {
        return price <= worstPrice;
    }

    @Override
    public void add(FlightsPath path) {
        if (path.price() > worstPrice) {
            return;
        }

        optionsLock.lock();
        try {
            if (options.size() == capacity && path.compareTo(options.last()) > 0) {
                return;
            }

            options.add(path.copy());
            if (options.size() > capacity) {
                options.pollLast();
            }
            if (options.size() == capacity) {
                worstPrice = options.last().price();
            }
        } finally {
            optionsLock.unlock();
        }
    }

    @Override
    public void addCount(long n) {
        count.add(n);
    }

    @Override
    public List<FlightsPath> getTop() {
        return new ArrayList<>(options);
    }

    @Override
    public long count() {
        return count.longValue();
    }
}
