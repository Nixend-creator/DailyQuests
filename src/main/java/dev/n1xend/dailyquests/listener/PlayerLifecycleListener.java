package dev.n1xend.dailyquests.listener;

import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import dev.n1xend.dailyquests.service.QuestService;
import dev.n1xend.dailyquests.service.StreakService;
import java.time.LocalDate;
import java.util.UUID;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Player lifecycle: pre-load, join, quit (standard §13). PreLogin -> startLoading (parallel
 * quest+streak) Join -> awaitReady, handleLogin, generateIfNeeded Quit -> flush caches sync
 */
public final class PlayerLifecycleListener implements Listener {

  private static final int TIMEOUT_S = 5;

  private final PlayerQuestCache questCache;
  private final PlayerStreakCache streakCache;
  private final QuestService questService;
  private final StreakService streakService;

  public PlayerLifecycleListener(
      PlayerQuestCache qc,
      PlayerStreakCache sc,
      QuestService qs,
      StreakService ss,
      LanguageManager lang,
      ComponentLogger logger) {
    this.questCache = qc;
    this.streakCache = sc;
    this.questService = qs;
    this.streakService = ss;
    // lang and logger reserved for future use — passed for API stability
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPreLogin(AsyncPlayerPreLoginEvent e) {
    if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
    UUID uuid = e.getUniqueId();
    questCache.startLoading(uuid);
    streakCache.startLoading(uuid);
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onJoin(PlayerJoinEvent e) {
    var player = e.getPlayer();
    UUID uuid = player.getUniqueId();
    questCache.awaitReady(uuid, TIMEOUT_S);
    streakCache.awaitReady(uuid, TIMEOUT_S);
    streakService.handleLogin(player);
    questService.generateIfNeeded(uuid, LocalDate.now());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onQuit(PlayerQuitEvent e) {
    UUID uuid = e.getPlayer().getUniqueId();
    questCache.flush(uuid);
    streakCache.flush(uuid);
  }
}
