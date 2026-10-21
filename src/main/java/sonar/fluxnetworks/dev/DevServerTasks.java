package sonar.fluxnetworks.dev;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import sonar.fluxnetworks.FluxNetworks;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Dev only: lets the client automation run code on the (integrated) server thread at the end of a server tick.
 */
public final class DevServerTasks {

    private static final Queue<Runnable> TASKS = new ConcurrentLinkedQueue<>();
    /** tasks run once per server tick for a number of ticks: {task, remaining ticks} */
    private static final java.util.List<Object[]> REPEATING = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static final DevServerTasks TICKER = new DevServerTasks();

    private DevServerTasks() {
    }

    public static void submit(Runnable task) {
        TASKS.add(task);
    }

    public static void repeat(int ticks, Runnable task) {
        REPEATING.add(new Object[]{task, ticks});
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        for (Object[] entry : REPEATING) {
            int left = (Integer) entry[1];
            if (left <= 0) {
                REPEATING.remove(entry);
                continue;
            }
            entry[1] = left - 1;
            try {
                ((Runnable) entry[0]).run();
            } catch (Throwable t) {
                FluxNetworks.logger.error("Dev repeating server task failed", t);
                REPEATING.remove(entry);
            }
        }
        Runnable task;
        while ((task = TASKS.poll()) != null) {
            try {
                task.run();
            } catch (Throwable t) {
                FluxNetworks.logger.error("Dev server task failed", t);
            }
        }
    }
}
