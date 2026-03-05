package dev.n1xend.dailyquests;

import dev.n1xend.dailyquests.api.DailyQuestsApiImpl;
import dev.n1xend.dailyquests.config.ConfigManager;
import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.module.ModuleManager;
import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import dev.n1xend.dailyquests.shutdown.ShutdownManager;
import dev.n1xend.dailyquests.util.StartupTimer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Точка входа плагина DailyQuests.
 *
 * <p>Порядок инициализации в onEnable строго соответствует стандарту §9: Config → Lang → Database →
 * Services → Commands → Listeners → Scheduler
 *
 * <p>[!] plugin.getInstance() — антипаттерн. Все зависимости через конструктор.
 */
public final class DailyQuestsPlugin extends JavaPlugin {

  // Все поля — package-private для тестов, но инициализируются только в onEnable
  ConfigManager configManager;
  LanguageManager lang;
  DatabaseManager db;
  PlayerQuestCache questCache;
  PlayerStreakCache streakCache;
  ModuleManager moduleManager;
  ShutdownManager shutdownManager;

  @Override
  public void onEnable() {
    StartupTimer timer = new StartupTimer(getLogger());

    try {
      // ── 1. Config ──────────────────────────────────────────────────
      timer.stage("Config");
      configManager = new ConfigManager(this);
      configManager.loadAndValidate();
      timer.end("Config");

      // ── 2. Language ────────────────────────────────────────────────
      timer.stage("Lang");
      lang = new LanguageManager(this);
      lang.loadAll();
      timer.end("Lang");

      // ── 3. Database ────────────────────────────────────────────────
      timer.stage("Database");
      db = new DatabaseManager(configManager.getRoot(), getLogger(), getDataFolder());
      db.connect();
      timer.end("Database");

      timer.stage("Migrations");
      db.migrate();
      timer.end("Migrations");

      // ── 4. Caches ──────────────────────────────────────────────────
      timer.stage("Cache");
      questCache = new PlayerQuestCache(db, getComponentLogger());
      streakCache = new PlayerStreakCache(db, getComponentLogger());
      timer.end("Cache");

      // ── 5. Modules (services, commands, listeners, scheduler) ──────
      timer.stage("Modules");
      moduleManager = new ModuleManager(this, configManager, lang, db, questCache, streakCache);
      moduleManager.enableAll();

      // ── 6. Register public API ────────────────────────────────────
      DailyQuestsApiImpl apiImpl =
          new DailyQuestsApiImpl(moduleManager.questService(), moduleManager.streakService());
      DailyQuestsApiImpl.register(apiImpl);
      timer.end("Modules");

      // ── 7. Shutdown manager ────────────────────────────────────────
      shutdownManager = new ShutdownManager(this, db, questCache, streakCache, moduleManager);

    } catch (Exception e) {
      getComponentLogger()
          .error(
              Component.text("[DailyQuests] FATAL: failed to enable — disabling plugin")
                  .color(NamedTextColor.RED),
              e);
      getServer().getPluginManager().disablePlugin(this);
      return;
    }

    timer.printSummary();

    getComponentLogger()
        .info(
            Component.text("[DailyQuests] v" + getPluginMeta().getVersion() + " enabled")
                .color(NamedTextColor.GREEN));
  }

  @Override
  public void onDisable() {
    DailyQuestsApiImpl.unregister();
    if (shutdownManager != null) {
      shutdownManager.shutdown();
    }
    getComponentLogger()
        .info(Component.text("[DailyQuests] Disabled").color(NamedTextColor.YELLOW));
  }
}
