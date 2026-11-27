package com.finora.banking.application.pattern.factory;

import com.finora.banking.application.pattern.strategy.TransactionStrategy;
import com.finora.banking.domain.model.TransactionType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Simple Factory selects configured, stateless strategies without per-request construction. */
public final class TransactionStrategyFactory {
    private final Map<TransactionType, TransactionStrategy> strategies;

    public TransactionStrategyFactory(List<TransactionStrategy> configured) {
        var map = new EnumMap<TransactionType, TransactionStrategy>(TransactionType.class);
        for (var strategy : configured) {
            if (map.putIfAbsent(strategy.type(), strategy) != null) {
                throw new IllegalArgumentException("Duplicate transaction strategy");
            }
        }
        if (map.size() != TransactionType.values().length) {
            throw new IllegalArgumentException("A strategy is required for every transaction type");
        }
        this.strategies = Map.copyOf(map);
    }

    public TransactionStrategy forType(TransactionType type) {
        return strategies.get(type);
    }
}
