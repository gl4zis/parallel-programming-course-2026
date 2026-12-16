package lab3.stage2;

import lab3.Answer;
import lab3.Answer.RouteResult;
import lab3.Flight;
import lab3.PriceKey;
import lab3.PriceResult;
import lab3.Search;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RouteStatus {
    private RouteStatus() {}

    public static Set<PriceKey> keys(Search search) {
        var keys = new LinkedHashSet<PriceKey>();
        for (var route : search.routes()) {
            for (var flight : route.flights()) {
                keys.add(flight.priceKey());
            }
        }
        return keys;
    }

    public static boolean allKnown(Search search, Map<PriceKey, PriceResult> okAnswers) {
        for (var route : search.routes()) {
            if (resolve(route, okAnswers).status() == Answer.Status.UNPRICED) {
                return false;
            }
        }
        return true;
    }

    public static List<RouteResult> resolveAll(Search search, Map<PriceKey, PriceResult> okAnswers) {
        var results = new ArrayList<RouteResult>();
        for (var route : search.routes()) {
            results.add(resolve(route, okAnswers));
        }
        return results;
    }

    private static RouteResult resolve(Search.Route route, Map<PriceKey, PriceResult> okAnswers) {
        int sum = 0;
        boolean unknown = false;
        for (Flight flight : route.flights()) {
            var result = okAnswers.get(flight.priceKey());
            if (result == null) {
                unknown = true;
                continue;
            }
            int price = result.priceOf(flight.id());
            if (price < 0) {
                return RouteResult.NO_SEATS;
            }
            sum += price;
        }
        return unknown ? RouteResult.UNPRICED : RouteResult.priced(sum);
    }
}
