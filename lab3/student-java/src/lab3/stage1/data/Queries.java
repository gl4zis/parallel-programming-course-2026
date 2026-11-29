package lab3.stage1.data;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class Queries implements Iterable<Queries.Query> {

    private final List<Query> queries;

    public Queries(String path) {
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of(path));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + path, e);
        }

        List<Query> list = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty()) {
                continue;
            }

            String[] p = line.split("\\s+");
            if (p.length != 3) {
                throw new IllegalArgumentException(path + ":" + (i + 1) + ": expected 'FROM TO D', got '" + line + "'");
            }

            int day;
            try {
                day = Integer.parseInt(p[2]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(path + ":" + (i + 1) + ": day is not a number: '" + p[2] + "'");
            }

            list.add(new Query(list.size() + 1, p[0], p[1], day));
        }
        queries = List.copyOf(list);
    }

    public List<Query> all() { return queries; }

    public int size() { return queries.size(); }

    public Query get(int number) { return queries.get(number - 1); }

    @Override
    public Iterator<Query> iterator() { return queries.iterator(); }

    public record Query(int number, String from, String to, int day) {
        public int dayStartMinute() { return day * 1440; }

        public int dayEndMinute() { return ((day + 1) * 1440) - 1; }

        @Override
        public String toString() { return "Q" + number + " " + from + " " + to + " " + day; }
    }
}
