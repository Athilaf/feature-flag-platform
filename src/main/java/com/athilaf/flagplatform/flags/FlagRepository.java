package com.athilaf.flagplatform.flags;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the current set of flag definitions behind a single AtomicReference so a refresh
 * swaps the whole map in one atomic operation. Readers either see the old map in full or the
 * new map in full -- never a map that is half-updated, which is what a plain
 * {@code ConcurrentHashMap} with per-entry puts during a bulk reload would allow.
 */
@Component
public class FlagRepository {

    private final AtomicReference<Map<String, FlagDefinition>> flags = new AtomicReference<>(Map.of());

    public Optional<FlagDefinition> find(String key) {
        return Optional.ofNullable(flags.get().get(key));
    }

    public Map<String, FlagDefinition> findAll() {
        return flags.get();
    }

    public void upsert(FlagDefinition definition) {
        flags.updateAndGet(current -> {
            var next = new java.util.HashMap<>(current);
            next.put(definition.key(), definition);
            return Map.copyOf(next);
        });
    }

    public void replaceAll(Map<String, FlagDefinition> newDefinitions) {
        flags.set(Map.copyOf(newDefinitions));
    }
}
