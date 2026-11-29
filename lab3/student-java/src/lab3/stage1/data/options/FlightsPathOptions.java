package lab3.stage1.data.options;

import lab3.stage1.data.FlightsPath;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

public class FlightsPathOptions implements FPOptions {

    private final int capacity;
    private final TreeSet<FlightsPath> options = new TreeSet<>();
    private long count = 0;
    private int worstPrice = Integer.MAX_VALUE;

    public FlightsPathOptions(int capacity) {
        this.capacity = capacity;
    }

    @Override
    public boolean mayAccept(int price) {
        return price <= worstPrice;
    }

    @Override
    public void add(FlightsPath path) {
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
    }

    @Override
    public void addCount(long n) {
        count += n;
    }

    @Override
    public List<FlightsPath> getTop() {
        return new ArrayList<>(options);
    }

    @Override
    public long count() {
        return count;
    }
}
