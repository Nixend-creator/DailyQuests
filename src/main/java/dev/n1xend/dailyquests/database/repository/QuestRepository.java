package dev.n1xend.dailyquests.database.repository;

import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Репозиторий квестов — только интерфейс, реализация в database/impl/.
 *
 * <p>Все методы синхронные (JDBC). Вызывать из Virtual Thread или IO executor, никогда с main
 * thread напрямую.
 */
public interface QuestRepository {

  /**
   * Загрузить активные и выполненные (не expired, не claimed) квесты игрока.
   *
   * @param uuid UUID игрока
   * @param definitions маппинг id → QuestDefinition для восстановления объектов
   */
  List<ActiveQuest> loadActiveQuests(
      UUID uuid, java.util.Map<String, dev.n1xend.dailyquests.quest.QuestDefinition> definitions);

  /** Сохранить квест (INSERT если id == -1, иначе UPDATE). */
  ActiveQuest save(ActiveQuest quest);

  /** Сохранить список квестов пачкой (batch INSERT). */
  void saveAll(List<ActiveQuest> quests);

  /** Пометить все квесты игрока с данным периодом и датой как EXPIRED. */
  void expireQuests(UUID uuid, QuestPeriod period, LocalDate assignedDate);

  /**
   * Пометить все ACTIVE квесты всех игроков за данную дату как EXPIRED. Вызывается при reset-е
   * (только для офлайн-игроков — онлайн сбрасываются через кэш).
   */
  void expireAllQuestsForDate(QuestPeriod period, LocalDate date);

  /** Удалить все квесты игрока (admin /dq reset). */
  void deleteAllForPlayer(UUID uuid);

  /** Количество выполненных квестов за дату (для статистики). */
  int countCompleted(UUID uuid, QuestPeriod period, LocalDate date);
}
