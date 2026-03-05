package dev.n1xend.dailyquests.streak;

import static org.junit.jupiter.api.Assertions.*;

import dev.n1xend.dailyquests.streak.StreakData.LoginOutcome;
import dev.n1xend.dailyquests.streak.StreakData.LoginResult;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Юнит-тесты StreakData — вся логика чистая Java, без Bukkit. */
class StreakDataTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 3, 3);
  private static final LocalDate YESTERDAY = TODAY.minusDays(1);
  private static final LocalDate TWO_DAYS_AGO = TODAY.minusDays(2);
  private static final UUID UUID_1 = UUID.randomUUID();

  // ── Первый вход ──────────────────────────────────────────────────────────

  @Test
  void freshPlayer_firstLogin_startsStreak() {
    StreakData data = StreakData.fresh(UUID_1);
    LoginResult result = data.applyLogin(TODAY, 1);

    assertEquals(LoginOutcome.CONTINUED, result.outcome());
    assertEquals(1, result.updated().currentStreak());
    assertEquals(1, result.updated().longestStreak());
    assertEquals(TODAY, result.updated().lastLoginDate());
  }

  // ── Продолжение серии ────────────────────────────────────────────────────

  @Test
  void loginYesterday_continues_streak() {
    StreakData data = new StreakData(UUID_1, 5, 5, YESTERDAY, false);
    LoginResult result = data.applyLogin(TODAY, 1);

    assertEquals(LoginOutcome.CONTINUED, result.outcome());
    assertEquals(6, result.updated().currentStreak());
    assertEquals(6, result.updated().longestStreak());
  }

  // ── Дедупликация ──────────────────────────────────────────────────────────

  @Test
  void loginSameDay_isDuplicate() {
    StreakData data = new StreakData(UUID_1, 3, 3, TODAY, false);
    LoginResult result = data.applyLogin(TODAY, 1);

    assertEquals(LoginOutcome.DUPLICATE, result.outcome());
    assertEquals(3, result.updated().currentStreak()); // не изменился
  }

  // ── Сброс серии ──────────────────────────────────────────────────────────

  @Test
  void missedDay_noGrace_resetsStreak() {
    StreakData data = new StreakData(UUID_1, 10, 10, TWO_DAYS_AGO, false);
    LoginResult result = data.applyLogin(TODAY, 0); // gracePeriod = 0

    assertEquals(LoginOutcome.BROKEN, result.outcome());
    assertEquals(1, result.updated().currentStreak());
    assertEquals(10, result.updated().longestStreak()); // рекорд сохранился
    assertEquals(10, result.brokenStreakLength());
  }

  // ── Grace period ──────────────────────────────────────────────────────────

  @Test
  void missedDay_withGrace_savesStreak() {
    StreakData data = new StreakData(UUID_1, 6, 6, TWO_DAYS_AGO, false);
    LoginResult result = data.applyLogin(TODAY, 1);

    assertEquals(LoginOutcome.GRACE_USED, result.outcome());
    assertEquals(7, result.updated().currentStreak());
    assertTrue(result.updated().graceUsed());
  }

  @Test
  void missedDay_graceAlreadyUsed_resetsStreak() {
    StreakData data = new StreakData(UUID_1, 6, 6, TWO_DAYS_AGO, true); // grace уже использован
    LoginResult result = data.applyLogin(TODAY, 1);

    assertEquals(LoginOutcome.BROKEN, result.outcome());
    assertEquals(1, result.updated().currentStreak());
    assertFalse(result.updated().graceUsed()); // сбросился вместе со streak
  }

  // ── Рекорд ───────────────────────────────────────────────────────────────

  @Test
  void longestStreak_updatesCorrectly() {
    StreakData data = new StreakData(UUID_1, 14, 14, YESTERDAY, false);
    LoginResult result = data.applyLogin(TODAY, 0);

    assertEquals(15, result.updated().currentStreak());
    assertEquals(15, result.updated().longestStreak());
  }

  @Test
  void afterReset_longestStreakPreserved() {
    StreakData data = new StreakData(UUID_1, 30, 30, TWO_DAYS_AGO, false);
    LoginResult result = data.applyLogin(TODAY, 0);

    assertEquals(LoginOutcome.BROKEN, result.outcome());
    assertEquals(30, result.updated().longestStreak()); // рекорд не сброшен
  }

  // ── Валидация ─────────────────────────────────────────────────────────────

  @Test
  void negativeStreak_throwsException() {
    assertThrows(IllegalArgumentException.class, () -> new StreakData(UUID_1, -1, 0, null, false));
  }
}
