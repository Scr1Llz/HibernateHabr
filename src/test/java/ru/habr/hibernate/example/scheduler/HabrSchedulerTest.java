package ru.habr.hibernate.example.scheduler;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HabrSchedulerTest {

    @Test
    void shouldExecuteTaskPeriodically() throws InterruptedException {
        CountDownLatch executions = new CountDownLatch(3);
        AtomicInteger counter = new AtomicInteger();

        HabrScheduler scheduler = new HabrScheduler(
                () -> {
                    counter.incrementAndGet();
                    executions.countDown();
                },
                100,
                TimeUnit.MILLISECONDS
        );

        try {
            scheduler.start();

            assertTrue(executions.await(3, TimeUnit.SECONDS));
            assertTrue(counter.get() >= 3);
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void shouldContinueAfterTaskException() throws InterruptedException {
        AtomicInteger attempts = new AtomicInteger();
        CountDownLatch successfulExecutions = new CountDownLatch(1);

        HabrScheduler scheduler = new HabrScheduler(
                () -> {
                    int attempt = attempts.incrementAndGet();

                    if (attempt == 1) {
                        throw new IllegalStateException("Тестовая ошибка");
                    }

                    successfulExecutions.countDown();
                },
                100,
                TimeUnit.MILLISECONDS
        );

        try {
            scheduler.start();

            assertTrue(successfulExecutions.await(3, TimeUnit.SECONDS));
            assertTrue(attempts.get() >= 2);
        } finally {
            scheduler.stop();
        }
    }
}
