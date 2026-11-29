package lab3.stage1;

import lab3.stage1.data.Queries;
import lab3.stage1.data.options.FPOptions;

public interface RoutesCalculator {
    FPOptions findCheapest(Queries.Query query, int topN, int maxTransfers);
}
