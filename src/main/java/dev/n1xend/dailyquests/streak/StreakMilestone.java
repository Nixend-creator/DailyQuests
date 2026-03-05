package dev.n1xend.dailyquests.streak;

import dev.n1xend.dailyquests.quest.Reward;
import java.util.Objects;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Описание milestone за streak (из quests.yml → streak-milestones).
 *
 * <p>repeatEvery > 0 означает: после первого достижения повторять каждые N дней. Например,
 * 7-дневный milestone с repeatEvery=7 → 7, 14, 21, 28...
 */
public record StreakMilestone(
    int days, Reward reward, String messageKey, int repeatEvery) { // 0 = не повторять

  public StreakMilestone {
    Objects.requireNonNull(reward, "reward");
    Objects.requireNonNull(messageKey, "messageKey");
    if (days < 1) throw new IllegalArgumentException("days must be >= 1");
  }

  public static StreakMilestone load(ConfigurationSection section) {
    int days = section.getInt("days");
    Reward reward = Reward.load(section.getConfigurationSection("rewards"));
    String msgKey =
        java.util.Objects.requireNonNullElse(
            section.getString("message"), "streak.milestone-" + days);
    int repeatEvery = section.getInt("repeat-every", 0);
    return new StreakMilestone(days, reward, msgKey, repeatEvery);
  }

  /**
   * Нужно ли выдать этот milestone при новом значении streak?
   *
   * @param newStreak текущая серия после входа
   * @param alreadyClaimed уже заявлен ли базовый milestone
   */
  public boolean shouldAward(int newStreak, boolean alreadyClaimed) {
    if (newStreak < days) return false;

    // Базовый milestone — только один раз
    if (!alreadyClaimed && newStreak == days) return true;

    // Повторяющийся bonus
    if (repeatEvery > 0 && alreadyClaimed) {
      int extra = newStreak - days;
      return extra > 0 && extra % repeatEvery == 0;
    }

    return false;
  }
}
