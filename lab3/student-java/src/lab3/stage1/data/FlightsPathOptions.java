package lab3.stage1.data;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Top-N cheapest paths plus the count of all found paths (count is added separately, see {@link #addCount}). */
public class FlightsPathOptions {

    private final int capacity;
    private final TreeSet<FlightsPath> options = new TreeSet<>();
    private long count = 0;
    private int worstPrice = Integer.MAX_VALUE;

    public FlightsPathOptions(int capacity) {
        this.capacity = capacity;
    }

    public boolean mayAccept(int price) {
        return price <= worstPrice;
    }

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

    public void addCount(long n) {
        count += n;
    }

    public List<FlightsPath> getTop() {
        return new ArrayList<>(options);
    }

    public long count() {
        return count;
    }
}
