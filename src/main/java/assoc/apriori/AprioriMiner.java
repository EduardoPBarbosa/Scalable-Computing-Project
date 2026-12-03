package assoc.apriori;

import assoc.core.AssociationMiner;
import assoc.core.ItemSet;
import assoc.core.TransactionDB;

import java.util.Map;
import java.util.concurrent.ForkJoinPool;

public class AprioriMiner implements AssociationMiner {
    @Override
    public String name() {
        return "apriori";
    }

    @Override
    public Map<ItemSet, Integer> mine(TransactionDB db, int minCount, ForkJoinPool pool) {
        return Map.of();
    }
}
