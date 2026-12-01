package ch.eneas.flipsdisguises.plugin;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Schedules work onto the server's main thread. */
public interface SyncTaskRunner {

    void runSync(Runnable task);

    /** Runs {@code task} on the main thread after {@code delayTicks} server ticks. */
    void runLater(Runnable task, long delayTicks);

    /** Runs {@code task} on the main thread; the future completes with its result, or exceptionally if it throws. */
    default <T> CompletableFuture<T> supplySync(Supplier<T> task) {
        CompletableFuture<T> done = new CompletableFuture<>();
        runSync(() -> {
            try {
                done.complete(task.get());
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        return done;
    }
}
