package lab3.stage1.concurrent;

import lab3.stage1.IndexedSchedule;
import lab3.stage1.RoutesCalculator;
import lab3.stage1.WorksStatCollector;
import lab3.stage1.consistent.ConsistentRoutesCalculator;
import lab3.stage1.data.FlightsPath;
import lab3.stage1.data.Queries;
import lab3.stage1.data.TransferQuery;
import lab3.stage1.data.TransfersConfig;
import lab3.stage1.data.options.FPOptions;
import lab3.stage1.data.options.FlightsPathOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ChunkedRoutesCalculator extends WorksStatCollector implements RoutesCalculator {

    private final IndexedSchedule schedule;
    private final ConsistentRoutesCalculator sequential;
    private final ExecutorService pool;
    private final int threads;
    private final int chunk;

    public ChunkedRoutesCalculator(IndexedSchedule schedule, int threads, int chunk) {
        this.schedule = schedule;
        this.sequential = new ConsistentRoutesCalculator(schedule);
        this.threads = threads;
        this.chunk = chunk;
        this.pool = Executors.newFixedThreadPool(threads, r -> {
            var t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
    }

    @Override
    public FPOptions findCheapest(Queries.Query query, int topN, int maxTransfers) {
        if (maxTransfers < 1) {
            return sequential.findCheapest(query, topN, maxTransfers);
        }

        var result = new FlightsPathOptions(topN);
        List<FlightsPath> units = collectUnits(new TransferQuery(query), result);

        int size = chunk > 0 ? chunk : Math.max(1, (units.size() + threads - 1) / threads);
        var next = new AtomicInteger();

        List<Callable<FlightsPathOptions>> workers = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            workers.add(() -> processChunks(units, next, size, query.to(), topN, maxTransfers));
        }

        try {
            for (Future<FlightsPathOptions> local : pool.invokeAll(workers)) {
                merge(local.get(), result);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        }
        return result;
    }

    private List<FlightsPath> collectUnits(TransferQuery query, FPOptions result) {
        var units = new ArrayList<FlightsPath>();
        for (var first : schedule.flightsFromAirportAndBetweenMinutes(query.from(), query.startFrom(), query.startTo())) {
            var path = new FlightsPath();
            path.flights().add(first);
            if (path.to().equals(query.endpoint())) {
                result.addCount(1);
                result.add(path);
            } else {
                units.add(path);
            }
        }
        return units;
    }

    private FlightsPathOptions processChunks(
            List<FlightsPath> units,
            AtomicInteger next,
            int chunk,
            String endpoint,
            int topN,
            int maxTransfers
    ) {
        long start = System.nanoTime();
        var local = new FlightsPathOptions(topN);
        var afterFirst = new TransfersConfig(maxTransfers).inc();

        for (int from; (from = next.getAndAdd(chunk)) < units.size(); ) {
            int to = Math.min(from + chunk, units.size());
            for (int i = from; i < to; i++) {
                var unit = units.get(i);
                sequential.findCheapestRecursively(new TransferQuery(unit, endpoint), unit, local, afterFirst);
            }
        }
        addWork(start);
        return local;
    }

    private static void merge(FPOptions local, FPOptions result) {
        result.addCount(local.count());
        for (var path : local.getTop()) {
            result.add(path);
        }
    }
}
