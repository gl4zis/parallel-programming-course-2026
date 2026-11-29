package lab3.stage1;

import lab3.Flight;
import lab3.Schedule;

import java.util.*;

public class IndexedSchedule {

    private final Schedule schedule;

    // Key: airport id. Value: departure minute -> flight ids
    private final Map<Integer, TreeMap<Integer, List<Integer>>> scheduleOfAirport;
    // Key: from-to (ex. DYX-CDG). Calculated as: fromId * nAirports + toId
    private final Map<Integer, TreeMap<Integer, List<Integer>>> scheduleByRoute;
    private final Map<Integer, Integer> minPriceByRoute;
    private final Map<Integer, TreeMap<Integer, Integer>> cumulativeCountByRoute;

    public IndexedSchedule(Schedule schedule) {
        this.schedule = schedule;
        this.scheduleOfAirport = new HashMap<>();
        this.scheduleByRoute = new HashMap<>();
        this.minPriceByRoute = new HashMap<>();
        this.cumulativeCountByRoute = new HashMap<>();

        for (int flightId = 0; flightId < schedule.nFlights; flightId++) {
            int fromId = schedule.from(flightId);
            int dep = schedule.dep(flightId);

            scheduleOfAirport.computeIfAbsent(fromId, k -> new TreeMap<>())
                    .computeIfAbsent(dep, k -> new ArrayList<>())
                    .add(flightId);

            int routeKey = calcRouteKey(fromId, schedule.to(flightId));
            scheduleByRoute.computeIfAbsent(routeKey, k -> new TreeMap<>())
                    .computeIfAbsent(dep, k -> new ArrayList<>())
                    .add(flightId);
            minPriceByRoute.merge(routeKey, schedule.price(flightId), Math::min);
        }

        scheduleByRoute.forEach((routeKey, byDep) -> {
            var cumulativeCount = new TreeMap<Integer, Integer>();
            var total = 0;
            for (var entry : byDep.entrySet()) {
                total += entry.getValue().size();
                cumulativeCount.put(entry.getKey(), total);
            }
            cumulativeCountByRoute.put(routeKey, cumulativeCount);
        });
    }

    private int calcRouteKey(int fromId, int toId) {
        return fromId * schedule.nAirports + toId;
    }

    private int calcRouteKey(String from, String to) {
        return calcRouteKey(schedule.airportId(from), schedule.airportId(to));
    }

    public List<Flight> flightsFromAirportAndBetweenMinutes(String from, int minutesFrom, int minutesTo) {
        var airportSchedule = scheduleOfAirport.get(schedule.airportId(from));
        if (airportSchedule == null) {
            return List.of();
        }
        var flightIds = airportSchedule.subMap(minutesFrom, minutesTo + 1).values();
        return flightIds.stream()
                .flatMap(Collection::stream)
                .map(schedule::flight)
                .toList();
    }

    public List<Flight> flightIdsByRouteAndBetweenMinutes(String from, String to, int minutesFrom, int minutesTo) {
        var routeSchedule = scheduleByRoute.get(calcRouteKey(from, to));
        if (routeSchedule == null) {
            return List.of();
        }
        return routeSchedule.subMap(minutesFrom, minutesTo + 1).values().stream()
                .flatMap(Collection::stream)
                .map(schedule::flight)
                .toList();
    }

    public int countByRouteAndBetweenMinutes(String from, String to, int minutesFrom, int minutesTo) {
        var cumulativeCount = cumulativeCountByRoute.get(calcRouteKey(from, to));
        if (cumulativeCount == null) {
            return 0;
        }
        var upToHi = cumulativeCount.floorEntry(minutesTo);
        if (upToHi == null) {
            return 0;
        }
        var beforeLo = cumulativeCount.lowerEntry(minutesFrom);
        if (beforeLo == null) {
            return upToHi.getValue();
        }
        return upToHi.getValue() - beforeLo.getValue();
    }

    public int minPriceOfRoute(String from, String to) {
        return minPriceByRoute.getOrDefault(calcRouteKey(from, to), Integer.MAX_VALUE);
    }
}
