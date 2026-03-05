package dev.n1xend.dailyquests.api;

import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.streak.StreakData;
import java.util.List;
import java.util.UUID;
import org.bukkit.entity.Player;

/**
 * Public API facade for DailyQuests.
 *
 * <p>Intended for third-party plugins that want to read quest/streak data without depending on
 * internal classes.
 *
 * <pre>{@code
 * DailyQuestsApi api = DailyQuestsApi.get();
 * int streak = api.getStreak(player.getUniqueId()).currentStreak();
 * }</pre>
 *
 * @author n1xend
 */
public interface DailyQuestsApi {

  /**
   * Returns the singleton API instance registered on plugin enable.
   *
   * @return the API, or {@code null} if DailyQuests is not loaded
   */
  static DailyQuestsApi get() {
    return DailyQuestsApiImpl.INSTANCE;
  }

  /**
   * Get all active (non-expired) quests for the given player.
   *
   * @param uuid player UUID
   * @return immutable list, empty if player is not loaded
   */
  List<ActiveQuest> getActiveQuests(UUID uuid);

  /**
   * Get streak data for the given player.
   *
   * @param uuid player UUID
   * @return streak data; a fresh zero-streak object if player is not loaded
   */
  StreakData getStreak(UUID uuid);

  /**
   * Force-assign a new quest to a player from the loaded definition pool. The quest is immediately
   * saved to the database and cached.
   *
   * @param player online player
   * @param questId quest definition id (as configured in quests.yml)
   * @return true if the quest was assigned successfully
   */
  boolean assignQuest(Player player, String questId);

  /**
   * Reset all quest and streak data for the given player. Equivalent to the in-game {@code /dq
   * reset <player>} command.
   *
   * @param uuid player UUID
   */
  void resetPlayer(UUID uuid);

  /**
   * Get the plugin version string, e.g. "1.2.3".
   *
   * @return version
   */
  String getVersion();
}
