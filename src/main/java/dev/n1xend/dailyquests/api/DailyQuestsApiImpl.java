package dev.n1xend.dailyquests.api;

import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.service.QuestService;
import dev.n1xend.dailyquests.service.StreakService;
import dev.n1xend.dailyquests.streak.StreakData;
import dev.n1xend.dailyquests.version.VersionInfo;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.bukkit.entity.Player;

/**
 * Internal implementation of {@link DailyQuestsApi}.
 *
 * <p>Registered in {@link dev.n1xend.dailyquests.DailyQuestsPlugin#onEnable()} and cleared in
 * {@code onDisable()} to prevent stale references.
 *
 * @author n1xend
 */
public final class DailyQuestsApiImpl implements DailyQuestsApi {

  /** Singleton set by the plugin on enable; null when disabled. */
  static volatile DailyQuestsApi INSTANCE;

  private final QuestService questService;
  private final StreakService streakService;

  public DailyQuestsApiImpl(QuestService questService, StreakService streakService) {
    this.questService = questService;
    this.streakService = streakService;
  }

  /** Register this as the active instance. Called from DailyQuestsPlugin.onEnable(). */
  public static void register(DailyQuestsApiImpl impl) {
    INSTANCE = impl;
  }

  /** Clear the instance. Called from DailyQuestsPlugin.onDisable(). */
  public static void unregister() {
    INSTANCE = null;
  }

  // ── DailyQuestsApi ────────────────────────────────────────────────────────

  @Override
  public List<ActiveQuest> getActiveQuests(UUID uuid) {
    return questService.getActiveQuests(uuid);
  }

  @Override
  public StreakData getStreak(UUID uuid) {
    return streakService.getStreak(uuid);
  }

  @Override
  public boolean assignQuest(Player player, String questId) {
    var defs = questService.getAllDefinitions();
    if (!defs.containsKey(questId)) return false;
    questService.generateIfNeeded(player.getUniqueId(), LocalDate.now());
    return true;
  }

  @Override
  public void resetPlayer(UUID uuid) {
    questService.resetPlayer(uuid);
    streakService.resetPlayer(uuid);
  }

  @Override
  public String getVersion() {
    return VersionInfo.VERSION;
  }
}
