package dev.n1xend.dailyquests.quest;

/** Статус активного квеста игрока. */
public enum QuestStatus {
  /** Квест назначен, прогресс идёт. */
  ACTIVE,
  /** Цель достигнута, ждёт получения награды. */
  COMPLETED,
  /** Награда получена. */
  CLAIMED,
  /** Истёк (сброшен при daily/weekly reset без выполнения). */
  EXPIRED;

  public boolean isTerminal() {
    return this == CLAIMED || this == EXPIRED;
  }
}
