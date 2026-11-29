package lab3.stage1.consistent;

import lab3.Flight;
import lab3.stage1.IndexedSchedule;
import lab3.stage1.RoutesCalculator;
import lab3.stage1.data.FlightsPath;
import lab3.stage1.data.Queries;
import lab3.stage1.data.TransferQuery;
import lab3.stage1.data.TransfersConfig;
import lab3.stage1.data.options.FPOptions;
import lab3.stage1.data.options.FlightsPathOptions;

import java.util.List;


public class ConsistentRoutesCalculator implements RoutesCalculator {

    private final IndexedSchedule schedule;

    public ConsistentRoutesCalculator(IndexedSchedule schedule) {
        this.schedule = schedule;
    }

    @Override
    public FPOptions findCheapest(Queries.Query query, int topN, int maxTransfers) {
        var options = new FlightsPathOptions(topN);

        findCheapestRecursively(
                new TransferQuery(query),
                new FlightsPath(),
                options,
                new TransfersConfig(maxTransfers)
        );

        return options;
    }

    private void findCheapestRecursively(
            TransferQuery query,
            FlightsPath path,
            FPOptions options,
            TransfersConfig transfers
    ) {
        if (!transfers.isValid()) {
            return;
        }

        if (transfers.isLast()) {
            addLastFlights(query, path, options);
            return;
        }

        List<Flight> flights = schedule.flightsFromAirportAndBetweenMinutes(
                query.from(),
                query.startFrom(),
                query.startTo()
        );

        for (var flight : flights) {
            if (path.canAdd(flight)) {
                path.flights().add(flight);

                if (path.to().equals(query.endpoint())) {
                    options.addCount(1);
                    options.add(path);
                } else {
                    findCheapestRecursively(
                            new TransferQuery(path, query.endpoint()),
                            path,
                            options,
                            transfers.inc()
                    );
                }
                path.poll();
            }
        }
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
