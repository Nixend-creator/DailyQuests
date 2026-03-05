package dev.n1xend.dailyquests.module;

import dev.n1xend.dailyquests.command.DqCommand;
import dev.n1xend.dailyquests.config.ConfigManager;
import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.debug.DebugLogger;
import dev.n1xend.dailyquests.gui.GuiListener;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.listener.CraftListener;
import dev.n1xend.dailyquests.listener.KillListener;
import dev.n1xend.dailyquests.listener.MineListener;
import dev.n1xend.dailyquests.listener.PlaceListener;
import dev.n1xend.dailyquests.listener.PlayerLifecycleListener;
import dev.n1xend.dailyquests.listener.WalkListener;
import dev.n1xend.dailyquests.papi.DailyQuestsExpansion;
import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import dev.n1xend.dailyquests.service.NotificationService;
import dev.n1xend.dailyquests.service.QuestService;
import dev.n1xend.dailyquests.service.ResetService;
import dev.n1xend.dailyquests.service.RewardService;
import dev.n1xend.dailyquests.service.StreakService;
import dev.n1xend.dailyquests.util.CooldownManager;
import java.time.Duration;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.LegacyPaperCommandManager;

/**
 * DI-контейнер: создаёт, связывает и запускает все модули плагина.
 *
 * <p>enableAll → initServices → registerListeners → registerCommands → resetSvc.start() <br>
 * disableAll → resetSvc.stop() <br>
 * reload → переконфигурирует сервисы без перезапуска пула БД
 */
public final class ModuleManager {

  private final Plugin plugin;
  private final ConfigManager cfg;
  private final LanguageManager lang;
  private final DatabaseManager db;
  private final PlayerQuestCache qc;
  private final PlayerStreakCache sc;

  private RewardService rewardSvc;
  private NotificationService notifySvc;
  private QuestService questSvc;
  private StreakService streakSvc;
  private ResetService resetSvc;
  private DebugLogger debug;

  public ModuleManager(
      Plugin plugin,
      ConfigManager cfg,
      LanguageManager lang,
      DatabaseManager db,
      PlayerQuestCache qc,
      PlayerStreakCache sc) {
    this.plugin = plugin;
    this.cfg = cfg;
    this.lang = lang;
    this.db = db;
    this.qc = qc;
    this.sc = sc;
  }

  public void enableAll() {
    initServices();
    registerListeners();
    registerCommands();
    resetSvc.start();
    plugin.getLogger().info("[ModuleManager] All modules enabled.");
  }

  private void initServices() {
    debug =
        new DebugLogger(
            plugin.getLogger(), cfg.getRoot().debug().enabled(), cfg.getRoot().debug().level());
    rewardSvc = new RewardService(plugin.getLogger());
    rewardSvc.hookVault();
    notifySvc = new NotificationService(lang);
    // QuestService больше не принимает LanguageManager — lang удалён как unused
    questSvc = new QuestService(qc, db, rewardSvc, plugin.getComponentLogger(), cfg.getRoot());
    questSvc.loadDefinitions(cfg.getQuestDefinitions());
    streakSvc = new StreakService(sc, lang, rewardSvc, plugin.getComponentLogger(), cfg.getRoot());
    streakSvc.loadMilestones(cfg.getStreakMilestones());
    resetSvc = new ResetService(plugin, questSvc, db, lang, plugin.getLogger(), cfg.getRoot());
  }

  private void registerListeners() {
    var pm = Bukkit.getPluginManager();
    pm.registerEvents(
        new PlayerLifecycleListener(qc, sc, questSvc, streakSvc, lang, plugin.getComponentLogger()),
        plugin);
    pm.registerEvents(new KillListener(questSvc, lang, debug), plugin);
    pm.registerEvents(new MineListener(questSvc, lang, debug, cfg.getRoot()), plugin);
    pm.registerEvents(new PlaceListener(questSvc, lang, debug), plugin);
    pm.registerEvents(new CraftListener(questSvc, lang, debug), plugin);
    pm.registerEvents(new WalkListener(questSvc, lang, debug), plugin);
    pm.registerEvents(new GuiListener(), plugin);

    if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
      new DailyQuestsExpansion(plugin, qc, sc).register();
      plugin.getLogger().info("[ModuleManager] PlaceholderAPI hooked.");
    }
  }

  private void registerCommands() {
    var cooldown = new CooldownManager(Duration.ofSeconds(2));
    // Cloud 2.0.0-beta.10: createNative() принадлежит LegacyPaperCommandManager.
    // PaperCommandManager (новый) создаётся через builder() и требует bootstrapper.
    // LegacyPaperCommandManager — правильный выбор для onEnable()-регистрации.
    LegacyPaperCommandManager<CommandSender> cm =
        LegacyPaperCommandManager.createNative(
            plugin, ExecutionCoordinator.<CommandSender>asyncCoordinator());
    new DqCommand(cm, questSvc, streakSvc, lang, notifySvc, cooldown, this, plugin).register();
  }

  public void disableAll() {
    if (resetSvc != null) resetSvc.stop();
    plugin.getLogger().info("[ModuleManager] All modules disabled.");
  }

  public ReloadResult reload() {
    long t0 = System.currentTimeMillis();
    try {
      cfg.reload();
      lang.loadAll();
      questSvc.loadDefinitions(cfg.getQuestDefinitions());
      streakSvc.loadMilestones(cfg.getStreakMilestones());
      debug.update(cfg.getRoot().debug().enabled(), cfg.getRoot().debug().level());
      long ms = System.currentTimeMillis() - t0;
      plugin.getLogger().info("[Reload] OK in " + ms + "ms.");
      return new ReloadResult(true, ms, null);
    } catch (Exception e) {
      plugin.getLogger().severe("[Reload] FAILED: " + e.getMessage());
      return new ReloadResult(false, System.currentTimeMillis() - t0, e.getMessage());
    }
  }

  public QuestService questService() {
    return questSvc;
  }

  public StreakService streakService() {
    return streakSvc;
  }

  public RewardService rewardService() {
    return rewardSvc;
  }

  public DebugLogger debugLogger() {
    return debug;
  }

  public record ReloadResult(boolean success, long ms, String error) {}
}
