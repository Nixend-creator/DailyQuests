package dev.n1xend.dailyquests.quest;

/**
 * Сложность квеста — влияет на вес при случайной выборке. Новичкам (мало времени на сервере)
 * HARD-квесты выпадают реже.
 */
public enum QuestDifficulty {
  EASY(100),
  MEDIUM(60),
  HARD(25);

  /** Базовый вес при генерации (выше = чаще выпадает). */
  private final int weight;

  QuestDifficulty(int weight) {
    this.weight = weight;
  }

  public int weight() {
    return weight;
  }
}
