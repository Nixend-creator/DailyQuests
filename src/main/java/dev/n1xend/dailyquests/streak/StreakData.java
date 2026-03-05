package dev.n1xend.dailyquests.streak;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Иммутабельное состояние streak (серии входов) игрока.
 *
 * <p>Все мутации возвращают новый экземпляр — безопасно для concurrent кэша.
 */
public record StreakData(
    UUID uuid,
    int currentStreak,
    int longestStreak,
    LocalDate lastLoginDate, // null = игрок ни разу не заходил
    boolean graceUsed) {

  public StreakData {
    Objects.requireNonNull(uuid, "uuid");
    if (currentStreak < 0) throw new IllegalArgumentException("currentStreak must be >= 0");
    if (longestStreak < 0) throw new IllegalArgumentException("longestStreak must be >= 0");
  }

  /** Новый игрок — ни разу не заходил. */
  public static StreakData fresh(UUID uuid) {
    return new StreakData(uuid, 0, 0, null, false);
  }

  // ── Запросы ──────────────────────────────────────────────────────────────

  /** Заходил ли игрок сегодня (дедупликация — несколько входов = 1 зачёт). */
  public boolean loginToday(LocalDate today) {
    return today.equals(lastLoginDate);
  }

  /** Заходил ли вчера (streak продолжается). */
  public boolean loginYesterday(LocalDate today) {
    return lastLoginDate != null && lastLoginDate.equals(today.minusDays(1));
  }

  /** Серия была активна, но пропущен день. */
  public boolean streakBroken(LocalDate today) {
    if (lastLoginDate == null) return false;
    return !loginToday(today) && !loginYesterday(today);
  }

  // ── With-методы ──────────────────────────────────────────────────────────

  /** Применить вход игрока. Возвращает новый StreakData + результат входа. */
  public LoginResult applyLogin(LocalDate today, int gracePeriodAllowed) {
    // Дедупликация — уже заходил сегодня
    if (loginToday(today)) {
      return new LoginResult(this, LoginOutcome.DUPLICATE);
    }

    // Продолжение серии
    if (lastLoginDate == null || loginYesterday(today)) {
      int newStreak = currentStreak + 1;
      int newLongest = Math.max(longestStreak, newStreak);
      StreakData updated = new StreakData(uuid, newStreak, newLongest, today, graceUsed);
      return new LoginResult(updated, LoginOutcome.CONTINUED);
    }

    // Серия прервана — проверить grace period
    if (!graceUsed && gracePeriodAllowed > 0) {
      int newStreak = currentStreak + 1;
      int newLongest = Math.max(longestStreak, newStreak);
      StreakData updated = new StreakData(uuid, newStreak, newLongest, today, true);
      return new LoginResult(updated, LoginOutcome.GRACE_USED);
    }

    // Сброс
    int brokenStreak = currentStreak;
    StreakData reset = new StreakData(uuid, 1, Math.max(longestStreak, 1), today, false);
    return new LoginResult(reset, LoginOutcome.BROKEN, brokenStreak);
  }

  // ── Вложенные типы ───────────────────────────────────────────────────────

  /** Результат применения входа — что произошло со streak. */
  public record LoginResult(
      StreakData updated, LoginOutcome outcome, int brokenStreakLength) { // > 0 только при BROKEN

    public LoginResult(StreakData updated, LoginOutcome outcome) {
      this(updated, outcome, 0);
    }
  }

  public enum LoginOutcome {
    /** Первый вход за сегодня, серия продолжается или началась. */
    CONTINUED,
    /** Игрок уже заходил сегодня — ничего не меняем. */
    DUPLICATE,
    /** Серия была бы сброшена, но использован grace period. */
    GRACE_USED,
    /** Серия сброшена — пропущен день и grace не доступен. */
    BROKEN
  }
}
