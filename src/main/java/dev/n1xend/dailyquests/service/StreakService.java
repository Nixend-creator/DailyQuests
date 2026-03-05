package dev.n1xend.dailyquests.service;

import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.event.StreakUpdatedEvent;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import dev.n1xend.dailyquests.streak.StreakData;
import dev.n1xend.dailyquests.streak.StreakData.LoginOutcome;
import dev.n1xend.dailyquests.streak.StreakData.LoginResult;
import dev.n1xend.dailyquests.streak.StreakMilestone;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Бизнес-логика streak: обработка входа, проверка milestones, уведомления. */
public final class StreakService {

  private final PlayerStreakCache streakCache;
  private final LanguageManager lang;
  private final RewardService rewardService;
  private final ConfigRoot config;

  // logger field intentionally omitted — reserved if debug logging needed later

  /** Список milestone из quests.yml, обновляется при reload. */
  private volatile List<StreakMilestone> milestones = List.of();

  public StreakService(
      PlayerStreakCache streakCache,
      LanguageManager lang,
      RewardService rewardService,
      ComponentLogger logger,
      ConfigRoot config) {

    this.streakCache = streakCache;
    this.lang = lang;
    this.rewardService = rewardService;
    this.config = config;
    // logger param kept for API stability
  }

  public void loadMilestones(List<StreakMilestone> milestones) {
    this.milestones = List.copyOf(milestones);
  }

  // ── Вход игрока ──────────────────────────────────────────────────────────

  /**
   * Применить вход игрока к его streak. Вызывать из PlayerJoinEvent (SYNC).
   *
   * <p>Уведомления отправляются здесь же — метод вызывается на main thread.
   */
  public void handleLogin(Player player) {
    UUID uuid = player.getUniqueId();
    LocalDate today = LocalDate.now();

    StreakData current = streakCache.get(uuid).orElse(StreakData.fresh(uuid));

    LoginResult result = current.applyLogin(today, config.streak().gracePeriod());

    // Сохраняем обновлённый streak в кэш + async БД
    streakCache.update(result.updated());

    // Fire API event (other plugins can listen)
    Bukkit.getPluginManager()
        .callEvent(
            new StreakUpdatedEvent(
                player, current, result.updated(), result.outcome(), result.brokenStreakLength()));

    // Уведомляем игрока в зависимости от исхода
    switch (result.outcome()) {
      case CONTINUED -> {
        if (result.updated().currentStreak() > 1) {
          // Не спамим при каждом входе — только если streak > 1
          lang.send(
              player, "streak.current", "streak", String.valueOf(result.updated().currentStreak()));
        }
      }
      case BROKEN -> {
        lang.send(player, "streak.broken", "streak", String.valueOf(result.brokenStreakLength()));
      }
      case GRACE_USED -> {
        lang.send(player, "streak.grace-used");
        lang.send(
            player, "streak.current", "streak", String.valueOf(result.updated().currentStreak()));
      }
      case DUPLICATE -> {
        /* Уже заходил сегодня — молчим */
      }
    }

    // Проверить milestones (только при реальном изменении streak)
    if (result.outcome() != LoginOutcome.DUPLICATE) {
      checkAndAwardMilestones(player, result.updated());
    }
  }

  // ── Milestones ────────────────────────────────────────────────────────────

  private void checkAndAwardMilestones(Player player, StreakData streak) {
    UUID uuid = player.getUniqueId();
    int currentStreak = streak.currentStreak();

    for (StreakMilestone milestone : milestones) {
      boolean alreadyClaimed = streakCache.isMilestoneClaimed(uuid, milestone.days());

      if (milestone.shouldAward(currentStreak, alreadyClaimed)) {
        // Выдать награду
        rewardService.give(player, milestone.reward());

        // Пометить базовый milestone как заявленный (повторяющийся не помечаем)
        if (!alreadyClaimed) {
          streakCache.markMilestoneClaimed(uuid, milestone.days());
        }

        // Отправить сообщение
        lang.send(player, milestone.messageKey());
      }
    }
  }

  // ── Запросы ──────────────────────────────────────────────────────────────

  public StreakData getStreak(UUID uuid) {
    return streakCache.get(uuid).orElse(StreakData.fresh(uuid));
  }

  /** Следующий незаявленный milestone для игрока (для /dq streak). */
  public StreakMilestone nextMilestone(UUID uuid) {
    StreakData streak = getStreak(uuid);
    return milestones.stream()
        .filter(m -> m.days() > streak.currentStreak())
        .min(java.util.Comparator.comparingInt(StreakMilestone::days))
        .orElse(null);
  }

  /** Полный сброс streak (admin /dq reset). */
  public void resetPlayer(UUID uuid) {
    streakCache.invalidate(uuid);
    Thread.ofVirtual()
        .start(
            () -> {
              streakCache.flush(uuid); // сохранить нечего, но очистит кэш milestones
            });
  }
}
