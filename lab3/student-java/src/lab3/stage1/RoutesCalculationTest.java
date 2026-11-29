package lab3.stage1;

import lab3.Schedule;
import lab3.stage1.concurrent.ForkJoinRoutesCalculator;
import lab3.stage1.consistent.ConsistentRoutesCalculator;
import lab3.stage1.data.Queries;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public class RoutesCalculationTest {

    private static final int TOP_N = 10;
    private static final int MAX_TRANSFERS = 2;
    private static final int WARMUP_ROUNDS = 3;

    // Usage: [--consistent | --fork N] [out-file] [comma-separated query numbers]
    static void main(String[] rawArgs) throws IOException {
        int threads = 0; // 0 = consistent
        var positional = new ArrayList<String>();
        for (int i = 0; i < rawArgs.length; i++) {
            switch (rawArgs[i]) {
                case "--consistent" -> threads = 0;
                case "--fork" -> threads = Integer.parseInt(rawArgs[++i]);
                default -> positional.add(rawArgs[i]);
            }
        }
        String[] args = positional.toArray(String[]::new);

        Path data = Path.of("../data");
        PrintStream out = args.length > 0 ? new PrintStream(Files.newOutputStream(Path.of(args[0])), true) : System.out;
        Set<Integer> only = args.length > 1
                ? Arrays.stream(args[1].split(",")).map(Integer::parseInt).collect(Collectors.toSet())
                : Set.of();

        long t0 = System.nanoTime();
        var schedule = Schedule.open(data.resolve("schedule.bin"));
        var indexedSchedule = new IndexedSchedule(schedule);
        System.err.printf("index built in %.3fs\n", (System.nanoTime() - t0) / 1_000_000_000d);

        RoutesCalculator calculator = threads == 0
                ? new ConsistentRoutesCalculator(indexedSchedule)
                : new ForkJoinRoutesCalculator(indexedSchedule, threads);
        System.err.println("calculator: " + (threads == 0 ? "consistent" : "fork, " + threads + " threads"));
        var queries = new Queries(data.resolve("queries.txt").toString());

        long tw = System.nanoTime();
        long checksum = 0;
        for (int round = 0; round < WARMUP_ROUNDS; round++) {
            for (var q : queries) {
                checksum += calculator.findCheapest(q, TOP_N, MAX_TRANSFERS).count();
            }
        }
        System.err.printf("warmup: %d rounds in %.3fs (checksum %d)\n",
                WARMUP_ROUNDS, (System.nanoTime() - tw) / 1_000_000_000d, checksum);

        if (calculator instanceof ForkJoinRoutesCalculator fj) {
            fj.resetWorkStats();
        }
        long t1 = System.nanoTime();
        for (var q : queries) {
            if (!only.isEmpty() && !only.contains(q.number())) {
                continue;
            }

            long start = System.nanoTime();
            var result = calculator.findCheapest(q, TOP_N, MAX_TRANSFERS);
            long ms = (System.nanoTime() - start) / 1_000_000;

            out.println(q + " count=" + result.count() + " ms=" + ms);
            for (var path : result.getTop()) {
                String ids = path.flights().stream()
                        .map(f -> String.valueOf(f.id()))
                        .collect(Collectors.joining("-"));
                out.println("  " + path.price() + " " + path.durationMins() + " " + ids);
            }
        }
        System.err.printf("queries calculated in %.3fs\n", (System.nanoTime() - t1) / 1_000_000_000d);

        if (out != System.out) {
            out.close();
        }

        if (calculator instanceof ForkJoinRoutesCalculator fj) {
            System.out.println("work per thread, ms:");
            fj.workPerThread().forEach((thread, nanos) ->
                    System.out.printf("  %s %.1f%n", thread, nanos / 1_000_000d));
        }
    }
}
