package edu.estu.bim2005.repo;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/* background task that saves changed repositories periodically and once more on close. */
public class AutoSaver implements AutoCloseable {

    private final List<FileRepository<?>> repositories;
    private final long intervalSeconds;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile Thread shutdownHook;

    public AutoSaver(Collection<? extends FileRepository<?>> repositories, long intervalSeconds) {
        if (intervalSeconds <= 0) {
            throw new IllegalArgumentException("Interval must be positive.");
        }
        this.repositories = List.copyOf(repositories);
        this.intervalSeconds = intervalSeconds;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "auto-save");
            thread.setDaemon(true);
            return thread;
        });
    }

    /* call once. Also registers a JVM shutdown hook so Ctrl+C still saves. */
    public void start() {
        if (closed.get() || !started.compareAndSet(false, true)) {
            return;
        }
        scheduler.scheduleWithFixedDelay(this::saveAll, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        shutdownHook = new Thread(this::close, "auto-save-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdownHook);
    }

    private void saveAll() {
        for (FileRepository<?> repository : repositories) {
            try {
                repository.flushIfDirty();
            } catch (RuntimeException e) {
                System.err.println("Auto-save failed: " + e.getMessage());
            }
        }
    }

    /* stops the background task & waits for a running save to finish, then saves one last time. */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return; // already closed (for example by "exit", then again by the shutdown hook)
        }
        if (shutdownHook != null && Thread.currentThread() != shutdownHook) {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM shutdown is already in progress
            }
        }
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        saveAll();
    }
}