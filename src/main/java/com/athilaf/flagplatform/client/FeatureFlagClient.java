package com.athilaf.flagplatform.client;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What other services would depend on. Never throws and never blocks on a down flag service:
 * a fresh cached value is served without a network call, a stale cached value is served if the
 * service is unreachable, and only a never-seen-before key falls back to the caller's default.
 */
public class FeatureFlagClient {

    private record CacheEntry(boolean value, Instant fetchedAt) {
    }

    private final FlagTransport transport;
    private final Clock clock;
    private final Duration freshFor;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public FeatureFlagClient(FlagTransport transport, Clock clock, Duration freshFor) {
        this.transport = transport;
        this.clock = clock;
        this.freshFor = freshFor;
    }

    public boolean isEnabled(String flagKey, String tenantId, String userId, boolean defaultValue) {
        String cacheKey = flagKey + "|" + tenantId + "|" + userId;
        CacheEntry cached = cache.get(cacheKey);

        if (cached != null && Duration.between(cached.fetchedAt(), clock.instant()).compareTo(freshFor) < 0) {
            return cached.value();
        }

        try {
            boolean value = transport.fetch(flagKey, tenantId, userId);
            cache.put(cacheKey, new CacheEntry(value, clock.instant()));
            return value;
        } catch (FlagTransportException e) {
            if (cached != null) {
                return cached.value();
            }
            return defaultValue;
        }
    }
}
