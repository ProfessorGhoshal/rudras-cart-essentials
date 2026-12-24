package com.rudra.rudylib;

import java.util.ArrayList;
import java.util.List;

public final class TickScheduler {

    private static final class ScheduledTask {
        int ticksRemaining;
        final Runnable action;

        ScheduledTask(int ticksRemaining, Runnable action) {
            this.ticksRemaining = ticksRemaining;
            this.action = action;
        }
    }

    private static final List<ScheduledTask> TASKS = new ArrayList<>();

    private TickScheduler() {
    }

    public static void schedule(int delayTicks, Runnable action) {
        TASKS.add(new ScheduledTask(Math.max(1, delayTicks), action));
    }

    public static void tick() {
        if (TASKS.isEmpty()) return;

        List<Runnable> ready = new ArrayList<>();
        List<ScheduledTask> remaining = new ArrayList<>();

        for (ScheduledTask task : TASKS) {
            task.ticksRemaining--;
            if (task.ticksRemaining <= 0) {
                ready.add(task.action);
            } else {
                remaining.add(task);
            }
        }

        TASKS.clear();
        TASKS.addAll(remaining);

        for (Runnable action : ready) {
            action.run();
        }
    }

    public static void clear() {
        TASKS.clear();
    }
}
