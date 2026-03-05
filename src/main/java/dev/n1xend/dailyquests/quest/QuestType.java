package dev.n1xend.dailyquests.quest;

/**
 * Типы квестов — определяют какой Bukkit-ивент трекить.
 *
 * <p>KILL → EntityDeathEvent <br>
 * MINE → BlockBreakEvent <br>
 * PLACE → BlockPlaceEvent <br>
 * CRAFT → CraftItemEvent <br>
 * WALK → PlayerMoveEvent (считаем блоки)
 */
public enum QuestType {
  KILL,
  MINE,
  PLACE,
  CRAFT,
  WALK;

  /** Человекочитаемый ключ для lang-файлов: "quest.type-kill" */
  public String langKey() {
    return "quest.type-" + name().toLowerCase(java.util.Locale.ROOT);
  }
}
