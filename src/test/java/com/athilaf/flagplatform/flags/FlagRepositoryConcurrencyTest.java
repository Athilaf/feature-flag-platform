package com.athilaf.flagplatform.flags;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class FlagRepositoryConcurrencyTest {

    @Test
    void readersNeverObserveAMissingKeyDuringAConcurrentRefresh() throws InterruptedException {
        FlagRepository repository = new FlagRepository();
        repository.replaceAll(Map.of("checkout", new FlagDefinition("checkout", true, 100, Map.of())));

        int readerCount = 50;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(readerCount);
        AtomicBoolean stopRefreshing = new AtomicBoolean(false);
        ConcurrentLinkedQueue<Exception> failures = new ConcurrentLinkedQueue<>();

        Thread refresher = new Thread(() -> {
            while (!stopRefreshing.get()) {
                repository.replaceAll(Map.of("checkout", new FlagDefinition("checkout", true, 100, Map.of())));
            }
        });
        refresher.start();

        List<Thread> readers = new java.util.ArrayList<>();
        for (int i = 0; i < readerCount; i++) {
            Thread reader = new Thread(() -> {
                try {
                    start.await();
                    for (int j = 0; j < 1000; j++) {
                        if (repository.find("checkout").isEmpty()) {
                            throw new AssertionError("reader observed a missing key mid-refresh");
                        }
                    }
                } catch (Exception e) {
                    failures.add(e);
                } finally {
                    done.countDown();
                }
            });
            readers.add(reader);
            reader.start();
        }

        start.countDown();
        done.await();
        stopRefreshing.set(true);
        refresher.join();

        assertThat(failures).isEmpty();
    }
}
