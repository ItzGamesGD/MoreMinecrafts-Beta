package dev.itzgamesgd.moreminecrafts.special.t3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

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
    }

    /**
     * Runs {@code step} first after {@code delay} ticks, then every {@code period} ticks while it returns true.
     * The argument is the step index (0, 1, 2…).
     */
    public static void repeat(ServerPlayer owner, int delay, int period, IntPredicate step) {
        PENDING.add(new Task(owner, Math.max(0, delay), Math.max(1, period), step));
    }

    /** Runs {@code action} once after {@code delay} ticks. */
    public static void later(ServerPlayer owner, int delay, Runnable action) {
        repeat(owner, delay, 1, i -> {
            action.run();
            return false;
        });
    }

    /** Number of live tasks owned by {@code owner} (tests, {@code /mmt3 state}). */
    public static int activeFor(ServerPlayer owner) {
        int n = 0;
        for (Task t : TASKS) if (t.owner == owner && !t.done) n++;
        for (Task t : PENDING) if (t.owner == owner) n++;
        return n;
    }

    /** Ends every running skill part of {@code owner} (tests; casts are otherwise never cut short). */
    public static void cancelAll(ServerPlayer owner) {
        for (Task t : TASKS) if (t.owner == owner) t.done = true;
        PENDING.removeIf(t -> t.owner == owner);
    }

    private static void tick() {
        TASKS.addAll(PENDING);
        PENDING.clear();
        for (Task task : TASKS) {
            if (task.done) continue;
            if (task.owner.isRemoved() || !task.owner.isAlive() || task.owner.level() != task.level) {
                task.done = true;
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
            else task.done = true;
        }
        TASKS.removeIf(t -> t.done);
    }

    private static final class Task {
        final ServerPlayer owner;
        final net.minecraft.world.level.Level level;
        final int period;
        final IntPredicate step;
        int wait;
        int index;
        boolean done;

        Task(ServerPlayer owner, int delay, int period, IntPredicate step) {
            this.owner = owner;
            this.level = owner.level();
            this.period = period;
            this.step = step;
            this.wait = delay;
        }
    }
}
