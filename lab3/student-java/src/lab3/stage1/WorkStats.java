package lab3.stage1;

import java.util.Map;

public interface WorkStats {
    void setTrackWork(boolean track);
    void resetWorkStats();
    Map<String, Long> workPerThread();
}
