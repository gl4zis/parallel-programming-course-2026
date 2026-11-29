package lab3.stage1.concurrent;

import lab3.Flight;
import lab3.stage1.IndexedSchedule;
import lab3.stage1.RoutesCalculator;
import lab3.stage1.WorksStatCollector;
import lab3.stage1.data.FlightsPath;
import lab3.stage1.data.Queries;
import lab3.stage1.data.TransferQuery;
import lab3.stage1.data.TransfersConfig;
import lab3.stage1.data.options.FPOptions;
import lab3.stage1.data.options.ThreadSafeFlightsPathOptions;

import java.util.List;
import java.util.Stack;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

public class ForkJoinRoutesCalculator extends WorksStatCollector implements RoutesCalculator {

    private final IndexedSchedule schedule;
    private final ForkJoinPool pool;

    public ForkJoinRoutesCalculator(IndexedSchedule schedule, int threads) {
        this.schedule = schedule;
        this.pool = new ForkJoinPool(threads);
    }

    @Override
    public FPOptions findCheapest(Queries.Query query, int topN, int maxTransfers) {
        var options = new ThreadSafeFlightsPathOptions(topN);

        pool.invoke(new CheapestPathsFinder(
                new TransferQuery(query),
                new FlightsPath(),
                options,
                new TransfersConfig(maxTransfers)
        ));

        return options;
    }

    private class CheapestPathsFinder extends RecursiveTask<Void> {

        private final TransferQuery query;
        private final FlightsPath path;
        private final FPOptions options;
        private final TransfersConfig transfers;

        private CheapestPathsFinder(
                TransferQuery query,
                FlightsPath path,
                FPOptions options,
                TransfersConfig transfers
        ) {
            this.query = query;
            this.path = path;
            this.options = options;
            this.transfers = transfers;
        }

        @Override
        protected Void compute() {
            long start = trackWork ? System.nanoTime() : 0;
            if (!transfers.isValid()) {
                return null;
            }

            if (transfers.isLast()) {
                addLastFlights(query, path, options);
                addWork(start);
                return null;
            }

            List<Flight> flights = schedule.flightsFromAirportAndBetweenMinutes(
                    query.from(),
                    query.startFrom(),
                    query.startTo()
            );

            Stack<RecursiveTask<?>> tasks = new Stack<>();
            for (var flight : flights) {
                if (path.canAdd(flight)) {
                    path.flights().add(flight);

                    if (path.to().equals(query.endpoint())) {
                        options.addCount(1);
                        options.add(path);
                    } else {
                        var finder = new CheapestPathsFinder(
                                new TransferQuery(path, query.endpoint()),
                                path.copy(),
                                options,
                                transfers.inc()
                        );

                        finder.fork();
                        tasks.push(finder);
                    }
                    path.poll();
                }
            }

            addWork(start);
            while (!tasks.isEmpty()) {
                tasks.pop().join();
            }
            return null;
        }

        private void addLastFlights(TransferQuery query, FlightsPath path, FPOptions options) {
            var count = schedule.countByRouteAndBetweenMinutes(
                    query.from(),
                    query.endpoint(),
                    query.startFrom(),
                    query.startTo()
            );
            options.addCount(count);

            var pathPrice = path.price();
            boolean mayImprove = count > 0
                    && options.mayAccept(pathPrice + schedule.minPriceOfRoute(query.from(), query.endpoint()));
            if (!mayImprove) {
                return;
            }

            var flights = schedule.flightIdsByRouteAndBetweenMinutes(
                    query.from(),
                    query.endpoint(),
                    query.startFrom(),
                    query.startTo()
            );
            for (var flight : flights) {
                // No need to check airports. Conflicts are impossible
                path.flights().add(flight);
                options.add(path);
                path.poll();
            }
        }
    }
}
