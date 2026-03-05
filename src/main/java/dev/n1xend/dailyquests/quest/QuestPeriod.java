package dev.n1xend.dailyquests.quest;

/** Периодичность квеста. */
public enum QuestPeriod {
  DAILY,
  WEEKLY;

  public String lowerName() {
    return name().toLowerCase(java.util.Locale.ROOT);
  }
}
