package com.betterpvp.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.betterpvp.BetterPvP;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Runs small pieces of server logic a few ticks later (second arrow, pull after the hit, freeze...). */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ServerScheduler {
    private static final List<Task> TASKS = new ArrayList<>();

    private static final class Task {
        int ticksLeft;
        final Runnable action;

        Task(int ticksLeft, Runnable action) {
            this.ticksLeft = ticksLeft;
            this.action = action;
        }
    }

    /** Runs {@code action} on the server thread after {@code ticks} server ticks (at least 1). */
    public static void schedule(int ticks, Runnable action) {
        TASKS.add(new Task(Math.max(1, ticks), action));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (TASKS.isEmpty()) {
            return;
        }
        List<Runnable> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task task = it.next();
            if (--task.ticksLeft <= 0) {
                due.add(task.action);
                it.remove();
            }
        }
        due.forEach(Runnable::run);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TASKS.clear();
    }

    private ServerScheduler() {}
}
