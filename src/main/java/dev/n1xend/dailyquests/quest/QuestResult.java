package dev.n1xend.dailyquests.quest;

import java.util.UUID;

/**
 * Типобезопасные результаты квест-операций (стандарт §6).
 *
 * <p>Sealed interface + records вместо исключений для ожидаемых сценариев. Используется с pattern
 * matching switch — компилятор гарантирует исчерпывающую обработку.
 *
 * <pre>{@code
 * switch (questService.claimReward(uuid, questId)) {
 *     case QuestResult.Claimed c    -> lang.send(player, "quest.claimed", "quest", c.quest().definition().id());
 *     case QuestResult.NotCompleted -> lang.send(player, "quest.not-completed");
 *     case QuestResult.AlreadyClaimed -> lang.send(player, "quest.already-claimed");
 *     case QuestResult.NotFound n   -> lang.send(player, "quest.not-found");
 * }
 * }</pre>
 */
public sealed interface QuestResult
    permits QuestResult.Claimed,
        QuestResult.NotCompleted,
        QuestResult.AlreadyClaimed,
        QuestResult.NotFound,
        QuestResult.Progress {

  /** Награда успешно выдана. */
  record Claimed(ActiveQuest quest) implements QuestResult {}

  /** Квест не выполнен — нельзя получить награду. */
  record NotCompleted(ActiveQuest quest) implements QuestResult {}

  /** Награда уже была получена ранее. */
  record AlreadyClaimed(ActiveQuest quest) implements QuestResult {}

  /** Квест с таким ID не найден у игрока. */
  record NotFound(UUID playerUuid, String questId) implements QuestResult {}

  /**
   * Прогресс обновлён.
   *
   * @param quest обновлённый квест
   * @param justCompleted true если именно этот инкремент завершил квест
   */
  record Progress(ActiveQuest quest, boolean justCompleted) implements QuestResult {}
}
