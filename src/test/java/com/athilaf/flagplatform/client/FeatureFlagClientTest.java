package com.athilaf.flagplatform.client;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagClientTest {

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void returnsLiveValueOnSuccess() throws FlagTransportException {
        FlagTransport transport = (key, tenant, user) -> true;
        var client = new FeatureFlagClient(transport, new MutableClock(), Duration.ofSeconds(30));

        assertThat(client.isEnabled("checkout", "tenant-a", "user-1", false)).isTrue();
    }

    @Test
    void doesNotCallTransportAgainWithinTheFreshWindow() throws FlagTransportException {
        AtomicInteger callCount = new AtomicInteger();
        FlagTransport transport = (key, tenant, user) -> {
            callCount.incrementAndGet();
            return true;
        };
        var client = new FeatureFlagClient(transport, new MutableClock(), Duration.ofSeconds(30));

        client.isEnabled("checkout", "tenant-a", "user-1", false);
        client.isEnabled("checkout", "tenant-a", "user-1", false);
        client.isEnabled("checkout", "tenant-a", "user-1", false);

        assertThat(callCount.get()).isEqualTo(1);
    }

    @Test
    void fallsBackToDefaultWhenTransportFailsAndNothingIsCached() {
        FlagTransport transport = (key, tenant, user) -> {
            throw new RuntimeException("boom");
        };
        var failingTransport = wrapThrowing(transport);
        var client = new FeatureFlagClient(failingTransport, new MutableClock(), Duration.ofSeconds(30));

        assertThat(client.isEnabled("checkout", "tenant-a", "user-1", true)).isTrue();
        assertThat(client.isEnabled("checkout", "tenant-a", "user-1", false)).isFalse();
    }

    @Test
    void fallsBackToStaleCacheRatherThanTheDefaultWhenTransportFailsLater() throws FlagTransportException {
        AtomicInteger callCount = new AtomicInteger();
        FlagTransport transport = (key, tenant, user) -> {
            if (callCount.incrementAndGet() == 1) {
                return true;
            }
            throw new RuntimeException("flag service is down");
        };
        var clock = new MutableClock();
        var client = new FeatureFlagClient(wrapThrowing(transport), clock, Duration.ofSeconds(30));

        assertThat(client.isEnabled("checkout", "tenant-a", "user-1", false)).isTrue();

        clock.advance(Duration.ofSeconds(60));
        assertThat(client.isEnabled("checkout", "tenant-a", "user-1", false))
                .as("stale cache beats the default when the service is unreachable")
                .isTrue();
    }

    private FlagTransport wrapThrowing(FlagTransport delegate) {
        return (key, tenant, user) -> {
            try {
                return delegate.fetch(key, tenant, user);
            } catch (RuntimeException e) {
                throw new FlagTransportException("wrapped", e);
            }
        };
    }
}
