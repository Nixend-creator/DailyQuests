package dev.n1xend.dailyquests.service;

import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import dev.n1xend.dailyquests.util.SchedulerUtil;
import dev.n1xend.dailyquests.util.SchedulerUtil.CancelHandle;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Проверяет daily/weekly сброс каждые 60s через сравнение LocalDate (Folia-safe, без cron).
 *
 * <p>Дополнительно отправляет предупреждение игрокам за N минут до полуночи
 * (streak.warning-minutes-before-midnight в config.yml).
 */
public final class ResetService {

  private static final long CHECK_TICKS = 20L * 60; // каждые 60 секунд

  private final Plugin plugin;
  private final QuestService qs;
  private final DatabaseManager db;
  private final LanguageManager lang;
  private final Logger logger;
  private final int warnMinutes;

  private LocalDate lastDaily;
  private LocalDate lastWeekly;
  private boolean warningSentToday = false;
  private CancelHandle timer;

  public ResetService(
      Plugin plugin,
      QuestService qs,
      DatabaseManager db,
      LanguageManager lang,
      Logger logger,
      ConfigRoot config) {
    this.plugin = plugin;
    this.qs = qs;
    this.db = db;
    this.lang = lang;
    this.logger = logger;
    this.warnMinutes = config.streak().warningMinutesBeforeMidnight();
  }

  public void start() {
    LocalDate today = LocalDate.now();
    lastDaily = today;
    lastWeekly = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    timer = SchedulerUtil.globalTimer(plugin, this::tick, CHECK_TICKS, CHECK_TICKS);
    logger.info("[Reset] Started. Pre-midnight warning at T-" + warnMinutes + "min.");
  }

  public void stop() {
    if (timer != null) {
      timer.cancel();
      timer = null;
    }
  }

  private void tick() {
    LocalDate today = LocalDate.now();

    // ── Daily reset ───────────────────────────────────────────────────────
    if (!today.equals(lastDaily)) {
      logger.info("[Reset] Daily reset: " + lastDaily + " → " + today);
      LocalDate yesterday = today.minusDays(1);
      Thread.ofVirtual()
          .start(() -> db.quests().expireAllQuestsForDate(QuestPeriod.DAILY, yesterday));
      for (Player p : Bukkit.getOnlinePlayers()) {
        qs.resetDailyForPlayer(p.getUniqueId(), today);
        lang.send(p, "quest.daily-reset");
      }
      lastDaily = today;
      warningSentToday = false;
    }

    // ── Weekly reset ──────────────────────────────────────────────────────
    LocalDate mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    if (!mon.equals(lastWeekly)) {
      logger.info("[Reset] Weekly reset: " + lastWeekly + " → " + mon);
      Thread.ofVirtual()
          .start(() -> db.quests().expireAllQuestsForDate(QuestPeriod.WEEKLY, mon.minusWeeks(1)));
      for (Player p : Bukkit.getOnlinePlayers()) {
        lang.send(p, "quest.weekly-reset");
      }
      lastWeekly = mon;
    }

    // ── Pre-midnight warning ───────────────────────────────────────────────
    if (warnMinutes > 0 && !warningSentToday) {
      LocalDateTime now = LocalDateTime.now();
      LocalDateTime midnight = today.plusDays(1).atTime(LocalTime.MIDNIGHT);
      long minutesLeft = Duration.between(now, midnight).toMinutes();
      if (minutesLeft <= warnMinutes) {
        warningSentToday = true;
        for (Player p : Bukkit.getOnlinePlayers()) {
          lang.send(p, "quest.reset-warning", "minutes", String.valueOf(minutesLeft));
        }
      }
    }
  }
}
