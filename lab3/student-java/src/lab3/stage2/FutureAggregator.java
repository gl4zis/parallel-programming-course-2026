package lab3.stage2;

import lab3.*;

import java.util.*;
import java.util.concurrent.*;

public final class FutureAggregator implements Aggregator {
    private final AirlineClient client;
    private final long marginNanos;
    // Все изменения состояния, включая таймеры, выполняются на одном потоке.
    private final ScheduledExecutorService loop = Executors.newSingleThreadScheduledExecutor();
    private final Map<String, Airline> airlines = new HashMap<>();

    public FutureAggregator(Kit kit) {
        client = kit.client();
        marginNanos = TimeUnit.MILLISECONDS.toNanos(kit.intOption("margin", 10));
        kit.limits().forEach((airline, limit) -> airlines.put(airline, new Airline(limit)));
    }

    @Override
    public CompletableFuture<Answer> search(Search search) {
        var state = new SearchState(search);
        loop.execute(state::start);
        return state.answer;
    }

    @Override
    public void close() {
        loop.shutdownNow();
    }

    private record Request(SearchState state, PriceKey key) {}

    private final class Airline {
        final Queue<Request> waiting = new ArrayDeque<>();
        int available;

        Airline(int limit) {
            available = limit;
        }

        void dispatch() {
            while (available > 0 && !waiting.isEmpty()) {
                var request = waiting.remove();
                var state = request.state();
                if (state.stopping || state.budget() <= 0) continue;

                var call = client.getAsync(request.key(), state.search.id());
                available--;
                state.active.add(call);
                call.future().whenCompleteAsync((result, error) -> {
                    available++;
                    state.onAnswer(call, request.key(), result);
                    if (!state.stopping && error == null && result.kind() == PriceResult.Kind.ERR) {
                        waiting.add(request);
                    }
                    dispatch();
                }, loop);
            }
        }
    }

    private final class SearchState {
        final Search search;
        final CompletableFuture<Answer> answer = new CompletableFuture<>();
        final Map<PriceKey, PriceResult> results = new HashMap<>();
        final Set<PriceCall> active = new HashSet<>();
        ScheduledFuture<?> timeout;
        boolean stopping;

        SearchState(Search search) {
            this.search = search;
        }

        long budget() {
            return search.remainingNanos() - marginNanos;
        }

        void start() {
            timeout = loop.schedule(this::stop, budget(), TimeUnit.NANOSECONDS);
            for (var key : RouteStatus.keys(search)) {
                var airline = airlines.get(key.airline());
                airline.waiting.add(new Request(this, key));
                airline.dispatch();
            }
        }

        void onAnswer(PriceCall call, PriceKey key, PriceResult result) {
            active.remove(call);
            boolean ok = result != null && result.ok();
            if (ok) results.put(key, result);
            if (stopping) {
                completeIfIdle();
            } else if (ok && RouteStatus.allKnown(search, results)) {
                stop();
            }
        }

        void stop() {
            stopping = true;
            timeout.cancel(false);
            for (var call : active) call.cancel();
            completeIfIdle();
        }

        // Если клиент уже получил OK, его обработчик мог ещё ждать в очереди loop.
        private void completeIfIdle() {
            if (active.isEmpty()) {
                answer.complete(Answer.of(search, RouteStatus.resolveAll(search, results)));
            }
        }
    }
}
