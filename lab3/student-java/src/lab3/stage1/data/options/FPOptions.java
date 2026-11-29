package lab3.stage1.data.options;

import lab3.stage1.data.FlightsPath;

import java.util.List;

public interface FPOptions {
    boolean mayAccept(int price);
    void add(FlightsPath path);
    void addCount(long n);
    List<FlightsPath> getTop();
    long count();
}
