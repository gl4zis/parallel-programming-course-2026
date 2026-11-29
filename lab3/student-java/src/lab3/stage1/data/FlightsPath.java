package lab3.stage1.data;

import lab3.Flight;

import java.util.ArrayList;
import java.util.List;

public class FlightsPath implements Comparable<FlightsPath> {

    private final List<Flight> flights = new ArrayList<>();

    public FlightsPath copy() {
        var copy = new FlightsPath();
        copy.flights.addAll(flights);
        return copy;
    }

    public void poll() {
        flights.removeLast();
    }

    public List<Flight> flights() {
        return flights;
    }

    public boolean canAdd(Flight flight) {
        if (flights.isEmpty()) {
            return true;
        }

        var lastFlight = flights.getLast();
        if (!lastFlight.to().equals(flight.from())) {
            return false;
        }
        var wait = flight.dep() - lastFlight.arr();
        if (wait < 60 || wait > 360) {
            return false;
        }
        return !visits(flight.to());
    }

    private boolean visits(String airport) {
        if (flights.getFirst().from().equals(airport)) {
            return true;
        }
        for (var flight : flights) {
            if (flight.to().equals(airport)) {
                return true;
            }
        }
        return false;
    }

    public String to() {
        return flights.getLast().to();
    }

    public int arr() {
        return flights.getLast().arr();
    }

    public int price() {
        return flights.stream().map(Flight::basePrice).mapToInt(Integer::intValue).sum();
    }

    public int durationMins() {
        return flights.getLast().arr() - flights.getFirst().dep();
    }

    @Override
    public int compareTo(FlightsPath o) {
        if (this.price() != o.price()) {
            return Integer.compare(this.price(), o.price());
        }

        if (this.durationMins() != o.durationMins()) {
            return Integer.compare(this.durationMins(), o.durationMins());
        }

        for (int i = 0; i < Math.min(this.flights.size(), o.flights.size()); i++) {
            var thisFlightId = this.flights.get(i).id();
            var otherFlightId = o.flights.get(i).id();
            if (thisFlightId != otherFlightId) {
                return Integer.compare(thisFlightId, otherFlightId);
            }
        }

        return Integer.compare(this.flights.size(), o.flights.size());
    }
}
