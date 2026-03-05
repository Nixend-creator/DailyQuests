package dev.n1xend.dailyquests.shutdown;

import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.module.ModuleManager;
import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.Plugin;

/**
 * Guaranteed shutdown order (standard §34): 1. Stop schedulers + unregister listeners
 * (ModuleManager.disableAll) 2. flushAll caches -> DB [!] BEFORE db.close() 3. Close HikariCP pool
 *
 * <p>Constructor matches DailyQuestsPlugin: new ShutdownManager(this, db, questCache, streakCache,
 * moduleManager)
 */
public final class ShutdownManager {

  private final Plugin plugin;
  private final DatabaseManager db;
  private final PlayerQuestCache qc;
  private final PlayerStreakCache sc;
  private final ModuleManager modules;

  public ShutdownManager(
      Plugin plugin,
      DatabaseManager db,
      PlayerQuestCache qc,
      PlayerStreakCache sc,
      ModuleManager modules) {
    this.plugin = plugin;
    this.db = db;
    this.qc = qc;
    this.sc = sc;
    this.modules = modules;
  }

  public void shutdown() {
    plugin.getComponentLogger().info(Component.text("[DailyQuests] Shutting down..."));
    long t0 = System.currentTimeMillis();

    // 1 – stop timers, unregister listeners
    try {
      modules.disableAll();
    } catch (Exception e) {
      plugin.getLogger().warning("[Shutdown] disableAll: " + e.getMessage());
    }

    // 2 – flush caches BEFORE closing pool
    try {
      qc.flushAll();
      sc.flushAll();
    } catch (Exception e) {
      plugin
          .getLogger()
          .severe("[Shutdown] flushAll FAILED - data loss possible: " + e.getMessage());
    }

    // 3 – close HikariCP pool
    try {
      db.close();
    } catch (Exception e) {
      plugin.getLogger().warning("[Shutdown] db.close: " + e.getMessage());
    }

    plugin
        .getComponentLogger()
        .info(
            Component.text(
                "[DailyQuests] Shutdown in " + (System.currentTimeMillis() - t0) + "ms."));
  }
}
