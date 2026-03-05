package dev.n1xend.dailyquests.quest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Состояние квеста конкретного игрока.
 *
 * <p>Иммутабельный record — любое изменение создаёт новый экземпляр через with-методы. Это
 * безопасно при concurrent доступе из листенеров и кэша.
 *
 * <p>Хранится в {@link dev.n1xend.dailyquests.player.PlayerQuestCache} и персистируется в БД.
 */
public record ActiveQuest(
    long id, // PK в БД, -1 если ещё не сохранён
    UUID playerUuid,
    QuestDefinition definition,
    int progress,
    QuestStatus status,
    LocalDate assignedDate,
    LocalDateTime completedAt, // null если не выполнен
    LocalDateTime claimedAt) { // null если не получена награда

  public ActiveQuest {
    Objects.requireNonNull(playerUuid, "playerUuid");
    Objects.requireNonNull(definition, "definition");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(assignedDate, "assignedDate");
    if (progress < 0) throw new IllegalArgumentException("progress must be >= 0");
  }

  // ── Фабрика ─────────────────────────────────────────────────────────────

  /** Создать новый активный квест для игрока (ещё не сохранён в БД, id = -1). */
  public static ActiveQuest create(UUID playerUuid, QuestDefinition def, LocalDate date) {
    return new ActiveQuest(-1L, playerUuid, def, 0, QuestStatus.ACTIVE, date, null, null);
  }

  // ── Запросы ──────────────────────────────────────────────────────────────

  public boolean isActive() {
    return status == QuestStatus.ACTIVE;
  }

  public boolean isCompleted() {
    return status == QuestStatus.COMPLETED;
  }

  public boolean isClaimed() {
    return status == QuestStatus.CLAIMED;
  }

  public boolean isExpired() {
    return status == QuestStatus.EXPIRED;
  }

  public int target() {
    return definition.amount();
  }

  /** Прогресс 0.0–1.0 для прогресс-бара в GUI. */
  public double progressFraction() {
    return Math.min(1.0, (double) progress / target());
  }

  /** Текстовый прогресс для ActionBar: "23/50". */
  public String progressDisplay() {
    return progress + "/" + target();
  }

  // ── With-методы (иммутабельные мутации) ─────────────────────────────────

  /** Инкрементировать прогресс. Если достигли цели — автоматически COMPLETED. */
  public ActiveQuest withProgressAdded(int delta) {
    int newProgress = Math.min(progress + delta, target());
    QuestStatus newStatus =
        (newProgress >= target() && status == QuestStatus.ACTIVE) ? QuestStatus.COMPLETED : status;
    LocalDateTime completedAt =
        (newStatus == QuestStatus.COMPLETED && this.completedAt == null)
            ? LocalDateTime.now()
            : this.completedAt;
    return new ActiveQuest(
        id, playerUuid, definition, newProgress, newStatus, assignedDate, completedAt, claimedAt);
  }

  /** Пометить как CLAIMED. */
  public ActiveQuest withClaimed() {
    if (status != QuestStatus.COMPLETED) {
      throw new IllegalStateException("Cannot claim quest that is not COMPLETED: " + status);
    }
    return new ActiveQuest(
        id,
        playerUuid,
        definition,
        progress,
        QuestStatus.CLAIMED,
        assignedDate,
        completedAt,
        LocalDateTime.now());
  }

  /** Пометить как EXPIRED (при ресете). */
  public ActiveQuest withExpired() {
    return new ActiveQuest(
        id,
        playerUuid,
        definition,
        progress,
        QuestStatus.EXPIRED,
        assignedDate,
        completedAt,
        claimedAt);
  }

  /** Присвоить ID после INSERT в БД. */
  public ActiveQuest withId(long dbId) {
    return new ActiveQuest(
        dbId, playerUuid, definition, progress, status, assignedDate, completedAt, claimedAt);
  }
}
