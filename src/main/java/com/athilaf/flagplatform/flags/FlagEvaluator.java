package com.athilaf.flagplatform.flags;

import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class FlagEvaluator {

    private final FlagRepository repository;

    public FlagEvaluator(FlagRepository repository) {
        this.repository = repository;
    }

    public boolean evaluate(String flagKey, String tenantId, String userId) {
        var definition = repository.find(flagKey).orElse(null);
        if (definition == null) {
            return false;
        }

        Boolean override = definition.tenantOverrides().get(tenantId);
        if (override != null) {
            return override;
        }

        if (!definition.enabled()) {
            return false;
        }
        if (definition.rolloutPercentage() >= 100) {
            return true;
        }
        if (definition.rolloutPercentage() <= 0) {
            return false;
        }

        return bucketFor(flagKey, userId) < definition.rolloutPercentage();
    }

    /**
     * Deterministic 0-99 bucket for a (flagKey, userId) pair. Must be stable across calls --
     * the same user must land in the same bucket every time, or a percentage rollout becomes a
     * coin flip on every request instead of a stable cohort. See
     * FlagEvaluatorTest#rolloutIsConsistentForTheSameUserAcrossManyCalls.
     */
    private int bucketFor(String flagKey, String userId) {
        int hash = Objects.hash(flagKey, userId);
        return Math.floorMod(hash, 100);
    }
}
