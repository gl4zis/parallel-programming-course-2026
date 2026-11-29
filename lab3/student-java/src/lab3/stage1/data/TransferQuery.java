package lab3.stage1.data;

public record TransferQuery(
        String from,
        String endpoint,
        int startFrom,
        int startTo
) {
    public TransferQuery(Queries.Query q) {
        this(q.from(), q.to(), q.dayStartMinute(), q.dayEndMinute());
    }

    public TransferQuery(FlightsPath lastPath, String endpoint) {
        this(lastPath.to(), endpoint, lastPath.arr() + 60, lastPath.arr() + 360);
    }
}