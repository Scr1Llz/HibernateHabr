package ru.habr.hibernate.example.scheduler;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class HabrScheduler {

    private final ScheduledExecutorService executor;
    private final Runnable task;
    private final long interval;
    private final TimeUnit timeUnit;

    public HabrScheduler(Runnable task, long interval, TimeUnit timeUnit) {
        if (interval <= 0) {
            throw new IllegalArgumentException("Интервал должен быть больше нуля");
        }

        this.task = task;
        this.interval = interval;
        this.timeUnit = timeUnit;
        this.executor = Executors.newSingleThreadScheduledExecutor();
    }

    public void start() {
        log.info("Планировщик запущен. Интервал: {} {}",
                interval, timeUnit);

        executor.scheduleWithFixedDelay(
                this::executeSafely,
                0,
                interval,
                timeUnit
        );
    }

    private void executeSafely() {
        try {
            task.run();
        } catch (Exception e) {
            log.error("Ошибка во время выполнения задачи планировщика", e);
        }
    }

    public void stop() {
        log.info("Остановка планировщика");

        executor.shutdown();

        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warn("Время ожидания завершения истекло. Принудительная остановка.");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
