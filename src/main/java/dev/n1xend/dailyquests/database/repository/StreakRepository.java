package dev.n1xend.dailyquests.database.repository;

import dev.n1xend.dailyquests.streak.StreakData;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Репозиторий streak-данных и milestone. */
public interface StreakRepository {

  /** Загрузить streak игрока. Empty если игрок ещё не заходил. */
  Optional<StreakData> load(UUID uuid);

  /** Сохранить (UPSERT — INSERT или UPDATE). */
  void save(StreakData data);

  /** Удалить все данные игрока (admin /dq reset). */
  void deleteAllForPlayer(UUID uuid);

  // ── Milestones ────────────────────────────────────────────────────────────

  /** Какие milestone (days) уже были заявлены игроком. */
  Set<Integer> loadClaimedMilestones(UUID uuid);

  /** Записать что milestone получен. */
  void saveMilestoneClaimed(UUID uuid, int milestoneDays);

  /** Удалить все заявленные milestone игрока (при reset). */
  void deleteMilestonesForPlayer(UUID uuid);
}
