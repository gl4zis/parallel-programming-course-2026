package lab3.stage2;

import lab3.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public final class BlockingAggregator implements Aggregator {
    private final AirlineClient client;
    private final long marginNanos;
    private final ExecutorService pool;
    private final ScheduledExecutorService deadlines = Executors.newSingleThreadScheduledExecutor();
    private final Map<String, Semaphore> slots = new HashMap<>();

    public BlockingAggregator(Kit kit) {
        client = kit.client();
        marginNanos = TimeUnit.MILLISECONDS.toNanos(kit.intOption("margin", 10));
        pool = Executors.newFixedThreadPool(kit.intOption("pool", 200));
        kit.limits().forEach((airline, limit) -> slots.put(airline, new Semaphore(limit, true)));
    }

    @Override
    public CompletableFuture<Answer> search(Search search) {
        var state = new SearchState(search);
        var timeout = deadlines.schedule(state::stop, state.budget(), TimeUnit.NANOSECONDS);
        state.answer.thenRun(() -> timeout.cancel(false));
        for (var key : RouteStatus.keys(search)) {
            pool.execute(() -> state.fetch(key));
        }
        return state.answer;
    }

    @Override
    public void close() {
        deadlines.shutdownNow();
        pool.shutdownNow();
    }

    private final class SearchState {
        final Search search;
        final CompletableFuture<Answer> answer = new CompletableFuture<>();
        final Map<PriceKey, PriceResult> results = new HashMap<>();
        final Set<Thread> active = new HashSet<>();
        boolean stopping;

        SearchState(Search search) {
            this.search = search;
        }

        long budget() {
            return search.remainingNanos() - marginNanos;
        }

        void fetch(PriceKey key) {
            synchronized (this) {
                if (stopping || budget() <= 0) return;
                active.add(Thread.currentThread());
            }

            PriceResult result = PriceResult.TIMEOUT;
            try {
                result = getPrice(key);
            } catch (InterruptedException ignored) {
                // Если запрос уже ушёл, get отправил CANCEL.
            } finally {
                leave(key, result);
            }
        }

        private PriceResult getPrice(PriceKey key) throws InterruptedException {
            var semaphore = slots.get(key.airline());
            while (semaphore.tryAcquire(budget(), TimeUnit.NANOSECONDS)) {
                try {
                    long left = budget();
                    if (left <= 0 || Thread.currentThread().isInterrupted()) break;
                    var result = client.get(key, search.id(), Duration.ofNanos(left));
                    if (result.kind() != PriceResult.Kind.ERR) return result;
                } finally {
                    semaphore.release();
                }
            }
            return PriceResult.TIMEOUT;
        }

        private synchronized void leave(PriceKey key, PriceResult result) {
            active.remove(Thread.currentThread());
            if (result.ok()) results.put(key, result);
            if (stopping) {
                completeIfIdle();
            } else if (result.ok() && RouteStatus.allKnown(search, results)) {
                // Только при досрочном завершении надо разбудить остальных.
                for (var thread : active) thread.interrupt();
                stop();
            }
        }

        synchronized void stop() {
            if (stopping) return;
            stopping = true;
            // У get и tryAcquire уже есть таймаут. Даём им выйти и забираем готовые OK.
            completeIfIdle();
        }

        // Ответ отдаёт либо таймер при пустом active, либо последний вышедший поток.
        private void completeIfIdle() {
            if (active.isEmpty()) {
                answer.complete(Answer.of(search, RouteStatus.resolveAll(search, results)));
            }
        }
    }
}
