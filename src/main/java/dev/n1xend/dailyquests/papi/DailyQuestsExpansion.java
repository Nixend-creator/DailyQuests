package dev.n1xend.dailyquests.papi;

import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import dev.n1xend.dailyquests.quest.QuestStatus;
import dev.n1xend.dailyquests.streak.StreakData;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;
import java.util.UUID;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * PlaceholderAPI expansion. persist=true (survives PAPI reload). Placeholders: %dq_streak%,
 * %dq_longest_streak%, %dq_quests_done%, %dq_next_reset%, %dq_weekly_reset% [!] onRequest() is
 * async - only thread-safe cache ops here.
 */
public final class DailyQuestsExpansion extends PlaceholderExpansion {

  private final Plugin plugin;
  private final PlayerQuestCache qc;
  private final PlayerStreakCache sc;

  public DailyQuestsExpansion(Plugin plugin, PlayerQuestCache qc, PlayerStreakCache sc) {
    this.plugin = plugin;
    this.qc = qc;
    this.sc = sc;
  }

  @Override
  public @NotNull String getIdentifier() {
    return "dq";
  }

  @Override
  public @NotNull String getAuthor() {
    return "n1xend";
  }

  @Override
  public @NotNull String getVersion() {
    return plugin.getPluginMeta().getVersion();
  }

  @Override
  public boolean persist() {
    return true;
  }

  @Override
  public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
    if (player == null) return "";
    UUID uuid = player.getUniqueId();
    return switch (params.toLowerCase(java.util.Locale.ROOT)) {
      case "streak" -> streakVal(uuid, false);
      case "longest_streak" -> streakVal(uuid, true);
      case "quests_done" -> questsDone(uuid);
      case "next_reset" -> fmt(secsUntil(false));
      case "weekly_reset" -> fmt(secsUntil(true));
      default -> null;
    };
  }

  private String streakVal(UUID u, boolean longest) {
    Optional<StreakData> o = sc.get(u);
    if (o.isEmpty()) return "0";
    return String.valueOf(longest ? o.get().longestStreak() : o.get().currentStreak());
  }

  private String questsDone(UUID u) {
    LocalDate today = LocalDate.now();
    long n =
        qc.getQuests(u)
            .map(
                l ->
                    l.stream()
                        .filter(q -> q.definition().period() == QuestPeriod.DAILY)
                        .filter(q -> q.assignedDate().equals(today))
                        .filter(
                            q ->
                                q.status() == QuestStatus.COMPLETED
                                    || q.status() == QuestStatus.CLAIMED)
                        .count())
            .orElse(0L);
    return String.valueOf(n);
  }

  private long secsUntil(boolean weekly) {
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime t =
        weekly
            ? LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay()
            : LocalDate.now().plusDays(1).atStartOfDay();
    return java.time.Duration.between(now, t).getSeconds();
  }

  private String fmt(long s) {
    if (s < 0) s = 0;
    return "%02d:%02d:%02d".formatted(s / 3600, (s % 3600) / 60, s % 60);
  }
}
