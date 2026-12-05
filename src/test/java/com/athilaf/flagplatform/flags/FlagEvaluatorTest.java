package com.athilaf.flagplatform.flags;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FlagEvaluatorTest {

    private FlagRepository repository;
    private FlagEvaluator evaluator;

    @BeforeEach
    void setUp() {
        repository = new FlagRepository();
        evaluator = new FlagEvaluator(repository);
    }

    @Test
    void unknownFlagIsAlwaysDisabled() {
        assertThat(evaluator.evaluate("does-not-exist", "tenant-a", "user-1")).isFalse();
    }

    @Test
    void disabledFlagIsDisabledForEveryone() {
        repository.upsert(new FlagDefinition("new-checkout", false, 100, Map.of()));
        assertThat(evaluator.evaluate("new-checkout", "tenant-a", "user-1")).isFalse();
    }

    @Test
    void tenantOverrideWinsOverGlobalDisabled() {
        repository.upsert(new FlagDefinition("new-checkout", false, 0, Map.of("tenant-a", true)));
        assertThat(evaluator.evaluate("new-checkout", "tenant-a", "user-1")).isTrue();
        assertThat(evaluator.evaluate("new-checkout", "tenant-b", "user-1")).isFalse();
    }

    @Test
    void zeroPercentRolloutDisablesEveryone() {
        repository.upsert(new FlagDefinition("new-checkout", true, 0, Map.of()));
        for (int i = 0; i < 50; i++) {
            assertThat(evaluator.evaluate("new-checkout", "tenant-a", "user-" + i)).isFalse();
        }
    }

    @Test
    void hundredPercentRolloutEnablesEveryone() {
        repository.upsert(new FlagDefinition("new-checkout", true, 100, Map.of()));
        for (int i = 0; i < 50; i++) {
            assertThat(evaluator.evaluate("new-checkout", "tenant-a", "user-" + i)).isTrue();
        }
    }

    @Test
    void rolloutIsConsistentForTheSameUserAcrossManyCalls() {
        repository.upsert(new FlagDefinition("new-checkout", true, 50, Map.of()));

        boolean first = evaluator.evaluate("new-checkout", "tenant-a", "user-42");
        for (int i = 0; i < 100; i++) {
            boolean result = evaluator.evaluate("new-checkout", "tenant-a", "user-42");
            assertThat(result)
                    .as("same user must get the same rollout decision on every call, not a coin flip")
                    .isEqualTo(first);
        }
    }

    @Test
    void rolloutPercentageRoughlyMatchesTheConfiguredShare() {
        repository.upsert(new FlagDefinition("new-checkout", true, 30, Map.of()));

        Map<Boolean, Integer> counts = new HashMap<>(Map.of(true, 0, false, 0));
        int sampleSize = 2000;
        for (int i = 0; i < sampleSize; i++) {
            boolean enabled = evaluator.evaluate("new-checkout", "tenant-a", "user-" + i);
            counts.merge(enabled, 1, Integer::sum);
        }

        double enabledShare = counts.get(true) / (double) sampleSize;
        assertThat(enabledShare).isBetween(0.20, 0.40);
    }
}
