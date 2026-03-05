package dev.n1xend.dailyquests.util;

import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Folia-aware scheduler wrapper (standard §22). Use: global(), region(), entity(), async() — never
 * Bukkit.getScheduler() directly.
 */
public final class SchedulerUtil {

  private static final boolean FOLIA;

  static {
    boolean f;
    try {
      Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
      f = true;
    } catch (ClassNotFoundException e) {
      f = false;
    }
    FOLIA = f;
  }

  private SchedulerUtil() {}

  public static void global(Plugin p, Runnable t) {
    if (FOLIA) Bukkit.getGlobalRegionScheduler().run(p, s -> t.run());
    else Bukkit.getScheduler().runTask(p, t);
  }

  public static void region(Plugin p, Location l, Runnable t) {
    if (FOLIA) Bukkit.getRegionScheduler().run(p, l, s -> t.run());
    else Bukkit.getScheduler().runTask(p, t);
  }

  public static void entity(Plugin p, Entity e, Runnable t) {
    if (FOLIA) e.getScheduler().run(p, s -> t.run(), null);
    else Bukkit.getScheduler().runTask(p, t);
  }

  public static void async(Plugin p, Runnable t) {
    if (FOLIA) Bukkit.getAsyncScheduler().runNow(p, s -> t.run());
    else Bukkit.getScheduler().runTaskAsynchronously(p, t);
  }

  public static void globalDelayed(Plugin p, Runnable t, long ticks) {
    if (FOLIA) Bukkit.getGlobalRegionScheduler().runDelayed(p, s -> t.run(), ticks);
    else Bukkit.getScheduler().runTaskLater(p, t, ticks);
  }

  public static CancelHandle globalTimer(Plugin p, Runnable t, long delay, long period) {
    if (FOLIA) {
      var st = Bukkit.getGlobalRegionScheduler().runAtFixedRate(p, s -> t.run(), delay, period);
      return st::cancel;
    } else {
      var bt = Bukkit.getScheduler().runTaskTimer(p, t, delay, period);
      return bt::cancel;
    }
  }

  public static CancelHandle asyncTimer(Plugin p, Runnable t, long initMs, long periodMs) {
    if (FOLIA) {
      var st =
          Bukkit.getAsyncScheduler()
              .runAtFixedRate(p, s -> t.run(), initMs, periodMs, TimeUnit.MILLISECONDS);
      return st::cancel;
    } else {
      var bt =
          Bukkit.getScheduler()
              .runTaskTimerAsynchronously(
                  p, t, Math.max(1, initMs / 50), Math.max(1, periodMs / 50));
      return bt::cancel;
    }
  }

  public static boolean isFolia() {
    return FOLIA;
  }

  @FunctionalInterface
  public interface CancelHandle {
    void cancel();
  }
}
