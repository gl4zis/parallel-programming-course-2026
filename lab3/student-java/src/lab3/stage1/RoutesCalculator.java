package lab3.stage1;

import lab3.stage1.data.FlightsPathOptions;
import lab3.stage1.data.Queries;

public interface RoutesCalculator {
    FlightsPathOptions findCheapest(Queries.Query query, int topN, int maxTransfers);
}
