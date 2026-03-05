package dev.n1xend.dailyquests.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Юнит-тесты ActiveQuest — чистая Java, без Bukkit. */
class ActiveQuestTest {

  private static final UUID UUID_1 = UUID.randomUUID();
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 3);

  private QuestDefinition killZombieDef;

  @BeforeEach
  void setUp() {
    killZombieDef =
        new QuestDefinition(
            "kill_zombie_50",
            QuestType.KILL,
            QuestPeriod.DAILY,
            "ZOMBIE",
            50,
            QuestDifficulty.EASY,
            Reward.EMPTY);
  }

  // ── Прогресс ─────────────────────────────────────────────────────────────

  @Test
  void initialProgress_isZero() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    assertEquals(0, quest.progress());
    assertEquals(QuestStatus.ACTIVE, quest.status());
  }

  @Test
  void addProgress_incrementsCorrectly() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest updated = quest.withProgressAdded(10);

    assertEquals(10, updated.progress());
    assertEquals(QuestStatus.ACTIVE, updated.status());
    assertNull(updated.completedAt());
  }

  @Test
  void addProgress_reachesTarget_completesQuest() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest updated = quest.withProgressAdded(50);

    assertEquals(50, updated.progress());
    assertEquals(QuestStatus.COMPLETED, updated.status());
    assertNotNull(updated.completedAt());
  }

  @Test
  void addProgress_overTarget_clampsAtTarget() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest updated = quest.withProgressAdded(100);

    assertEquals(50, updated.progress()); // зажато, не 100
    assertEquals(QuestStatus.COMPLETED, updated.status());
  }

  @Test
  void addProgress_whenCompleted_doesNotChange() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest completed = quest.withProgressAdded(50);
    ActiveQuest again = completed.withProgressAdded(10);

    assertEquals(QuestStatus.COMPLETED, again.status()); // статус не откатывается
    assertEquals(50, again.progress());
  }

  // ── Progressfraction ────────────────────────────────────────────────────

  @Test
  void progressFraction_calculatesCorrectly() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest p25 = quest.withProgressAdded(25);

    assertEquals(0.5, p25.progressFraction(), 0.001);
  }

  @Test
  void progressFraction_neverExceedsOne() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest completed = quest.withProgressAdded(50);

    assertEquals(1.0, completed.progressFraction(), 0.001);
  }

  // ── Claim ────────────────────────────────────────────────────────────────

  @Test
  void claim_completedQuest_works() {
    ActiveQuest completed = ActiveQuest.create(UUID_1, killZombieDef, TODAY).withProgressAdded(50);
    ActiveQuest claimed = completed.withClaimed();

    assertEquals(QuestStatus.CLAIMED, claimed.status());
    assertNotNull(claimed.claimedAt());
  }

  @Test
  void claim_activeQuest_throwsException() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);

    assertThrows(IllegalStateException.class, quest::withClaimed);
  }

  // ── Expire ───────────────────────────────────────────────────────────────

  @Test
  void expire_setsExpiredStatus() {
    ActiveQuest quest = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest expired = quest.withExpired();

    assertEquals(QuestStatus.EXPIRED, expired.status());
    assertTrue(expired.status().isTerminal());
  }

  // ── MatchTarget ──────────────────────────────────────────────────────────

  @Test
  void matchesTarget_exactMatch() {
    assertTrue(killZombieDef.matchesTarget("ZOMBIE"));
  }

  @Test
  void matchesTarget_caseInsensitive() {
    assertTrue(killZombieDef.matchesTarget("zombie"));
  }

  @Test
  void matchesTarget_anyTarget_alwaysTrue() {
    QuestDefinition anyDef =
        new QuestDefinition(
            "place_any",
            QuestType.PLACE,
            QuestPeriod.DAILY,
            "ANY",
            100,
            QuestDifficulty.EASY,
            Reward.EMPTY);
    assertTrue(anyDef.matchesTarget("OAK_LOG"));
    assertTrue(anyDef.matchesTarget("STONE"));
  }

  @Test
  void matchesTarget_wrongTarget_returnsFalse() {
    assertFalse(killZombieDef.matchesTarget("SKELETON"));
  }

  // ── Иммутабельность ──────────────────────────────────────────────────────

  @Test
  void withProgress_doesNotMutateOriginal() {
    ActiveQuest original = ActiveQuest.create(UUID_1, killZombieDef, TODAY);
    ActiveQuest updated = original.withProgressAdded(25);

    assertEquals(0, original.progress());
    assertEquals(25, updated.progress());
    assertNotSame(original, updated);
  }
}
