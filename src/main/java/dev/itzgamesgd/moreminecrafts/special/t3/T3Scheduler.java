package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Server-tick runner for the multi-tick parts of T3 skills (waves, falls, delayed strikes). A task belongs to its
 * caster and stops when the caster leaves, dies or changes dimension; it is never saved (an interrupted cast just ends).
 */
public final class T3Scheduler {
    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> PENDING = new ArrayList<>();

    private T3Scheduler() {}

    static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (Task t : TASKS) t.stop();
            for (Task t : PENDING) t.stop();
            TASKS.clear();
            PENDING.clear();
        });
    }

    /**
     * Runs {@code step} first after {@code delay} ticks, then every {@code period} ticks while it returns true.
     * The argument is the step index (0, 1, 2…).
     */
    public static void repeat(ServerPlayer owner, int delay, int period, IntPredicate step) {
        repeat(owner, delay, period, step, null);
    }

    /**
     * Same as {@link #repeat(ServerPlayer, int, int, IntPredicate)}, with a cleanup callback {@code onStop} that runs
     * once whenever the task finishes, throws, is cancelled, or stops because the caster left, died or changed dimension.
     */
    public static void repeat(ServerPlayer owner, int delay, int period, IntPredicate step, @Nullable Runnable onStop) {
        PENDING.add(new Task(owner, Math.max(0, delay), Math.max(1, period), step, onStop));
    }

    /** Runs {@code action} once after {@code delay} ticks. */
    public static void later(ServerPlayer owner, int delay, Runnable action) {
        later(owner, delay, action, null);
    }

    /** Runs {@code action} once after {@code delay} ticks, calling {@code onStop} once when the task ends or is interrupted. */
    public static void later(ServerPlayer owner, int delay, Runnable action, @Nullable Runnable onStop) {
        repeat(owner, delay, 1, i -> {
            action.run();
            return false;
        }, onStop);
    }

    /** Number of live tasks owned by {@code owner} (tests, {@code /mmt3 state}). */
    public static int activeFor(ServerPlayer owner) {
        int n = 0;
        for (Task t : TASKS) if (t.owner == owner && !t.done) n++;
        for (Task t : PENDING) if (t.owner == owner && !t.done) n++;
        return n;
    }

    /** Ends every running skill part of {@code owner} (tests; casts are otherwise never cut short). */
    public static void cancelAll(ServerPlayer owner) {
        for (Task t : TASKS) if (t.owner == owner) t.stop();
        PENDING.removeIf(t -> {
            if (t.owner == owner) {
                t.stop();
                return true;
            }
            return false;
        });
    }

    private static void tick() {
        TASKS.addAll(PENDING);
        PENDING.clear();
        for (Task task : TASKS) {
            if (task.done) continue;
            if (task.owner.isRemoved() || !task.owner.isAlive() || task.owner.level() != task.level) {
                task.stop();
                continue;
            }
            if (task.wait > 0) {
                task.wait--;
                continue;
            }
            boolean again;
            try {
                again = task.step.test(task.index++);
            } catch (RuntimeException e) {
                dev.itzgamesgd.moreminecrafts.MoreMinecrafts.LOGGER.error("T3 skill task failed", e);
                again = false;
            }
            if (again) task.wait = task.period - 1;
            else task.stop();
        }
        TASKS.removeIf(t -> t.done);
    }

    private static final class Task {
        final ServerPlayer owner;
        final net.minecraft.world.level.Level level;
        final int period;
        final IntPredicate step;
        final @Nullable Runnable onStop;
        int wait;
        int index;
        boolean done;
        boolean stopped;

        Task(ServerPlayer owner, int delay, int period, IntPredicate step, @Nullable Runnable onStop) {
            this.owner = owner;
            this.level = owner.level();
            this.period = period;
            this.step = step;
            this.onStop = onStop;
            this.wait = delay;
        }

        void stop() {
            done = true;
            if (stopped) return;
            stopped = true;
            if (onStop != null) {
                try {
                    onStop.run();
                } catch (RuntimeException e) {
                    dev.itzgamesgd.moreminecrafts.MoreMinecrafts.LOGGER.error("T3 skill task cleanup failed", e);
                }
            }
        }
    }
}
