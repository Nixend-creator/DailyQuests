package dev.n1xend.dailyquests.database.impl;

import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.database.repository.QuestRepository;
import dev.n1xend.dailyquests.exception.DatabaseException;
import dev.n1xend.dailyquests.quest.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SQL-реализация репозитория квестов.
 *
 * <p>[!] ВСЕГДА PreparedStatement + try-with-resources. НИКОГДА string concatenation. [!] Все
 * методы блокирующие — вызывать из Virtual Thread или IO executor.
 */
public final class SqlQuestRepository implements QuestRepository {

  private final DatabaseManager db;

  public SqlQuestRepository(DatabaseManager db) {
    this.db = db;
  }

  // ── Load ─────────────────────────────────────────────────────────────────

  @Override
  public List<ActiveQuest> loadActiveQuests(UUID uuid, Map<String, QuestDefinition> definitions) {
    String sql =
        """
            SELECT id, quest_id, quest_type, progress, target, status,
                   assigned_date, completed_at, claimed_at
            FROM dq_player_quests
            WHERE uuid = ?
              AND status IN ('active', 'completed')
            ORDER BY assigned_date DESC
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {

      ps.setString(1, uuid.toString());

      try (ResultSet rs = ps.executeQuery()) {
        List<ActiveQuest> result = new ArrayList<>();
        while (rs.next()) {
          String questId = rs.getString("quest_id");
          QuestDefinition def = definitions.get(questId);
          if (def == null) continue; // квест удалён из конфига — пропустить

          result.add(mapRow(rs, uuid, def));
        }
        return result;
      }

    } catch (SQLException e) {
      throw new DatabaseException("loadActiveQuests failed for " + uuid, e);
    }
  }

  // ── Save ─────────────────────────────────────────────────────────────────

  @Override
  public ActiveQuest save(ActiveQuest quest) {
    if (quest.id() == -1L) {
      return insert(quest);
    } else {
      update(quest);
      return quest;
    }
  }

  private ActiveQuest insert(ActiveQuest quest) {
    String sql =
        """
            INSERT INTO dq_player_quests
                (uuid, quest_id, quest_type, progress, target, status, assigned_date, completed_at, claimed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

      ps.setString(1, quest.playerUuid().toString());
      ps.setString(2, quest.definition().id());
      ps.setString(3, quest.definition().period().lowerName());
      ps.setInt(4, quest.progress());
      ps.setInt(5, quest.target());
      ps.setString(6, quest.status().name().toLowerCase(java.util.Locale.ROOT));
      ps.setString(7, quest.assignedDate().toString());
      ps.setString(8, quest.completedAt() != null ? quest.completedAt().toString() : null);
      ps.setString(9, quest.claimedAt() != null ? quest.claimedAt().toString() : null);

      ps.executeUpdate();

      try (ResultSet keys = ps.getGeneratedKeys()) {
        if (keys.next()) return quest.withId(keys.getLong(1));
      }
      return quest;

    } catch (SQLException e) {
      throw new DatabaseException("insert quest failed for " + quest.playerUuid(), e);
    }
  }

  private void update(ActiveQuest quest) {
    String sql =
        """
            UPDATE dq_player_quests
            SET progress = ?, status = ?, completed_at = ?, claimed_at = ?
            WHERE id = ?
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {

      ps.setInt(1, quest.progress());
      ps.setString(2, quest.status().name().toLowerCase(java.util.Locale.ROOT));
      ps.setString(3, quest.completedAt() != null ? quest.completedAt().toString() : null);
      ps.setString(4, quest.claimedAt() != null ? quest.claimedAt().toString() : null);
      ps.setLong(5, quest.id());

      ps.executeUpdate();

    } catch (SQLException e) {
      throw new DatabaseException("update quest failed id=" + quest.id(), e);
    }
  }

  // ── Batch ────────────────────────────────────────────────────────────────

  @Override
  public void saveAll(List<ActiveQuest> quests) {
    if (quests.isEmpty()) return;
    // Простая реализация через batch INSERT
    String sql =
        """
            INSERT INTO dq_player_quests
                (uuid, quest_id, quest_type, progress, target, status, assigned_date)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {

      c.setAutoCommit(false);
      for (ActiveQuest q : quests) {
        ps.setString(1, q.playerUuid().toString());
        ps.setString(2, q.definition().id());
        ps.setString(3, q.definition().period().lowerName());
        ps.setInt(4, q.progress());
        ps.setInt(5, q.target());
        ps.setString(6, q.status().name().toLowerCase(java.util.Locale.ROOT));
        ps.setString(7, q.assignedDate().toString());
        ps.addBatch();
      }
      ps.executeBatch();
      c.commit();

    } catch (SQLException e) {
      throw new DatabaseException("saveAll quests failed", e);
    }
  }

  // ── Expire ───────────────────────────────────────────────────────────────

  @Override
  public void expireQuests(UUID uuid, QuestPeriod period, LocalDate assignedDate) {
    String sql =
        """
            UPDATE dq_player_quests
            SET status = 'expired'
            WHERE uuid = ? AND quest_type = ? AND assigned_date = ? AND status = 'active'
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {

      ps.setString(1, uuid.toString());
      ps.setString(2, period.lowerName());
      ps.setString(3, assignedDate.toString());
      ps.executeUpdate();

    } catch (SQLException e) {
      throw new DatabaseException("expireQuests failed for " + uuid, e);
    }
  }

  @Override
  public void expireAllQuestsForDate(QuestPeriod period, LocalDate date) {
    String sql =
        """
            UPDATE dq_player_quests
            SET status = 'expired'
            WHERE quest_type = ? AND assigned_date = ? AND status = 'active'
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {

      ps.setString(1, period.lowerName());
      ps.setString(2, date.toString());
      ps.executeUpdate();

    } catch (SQLException e) {
      throw new DatabaseException("expireAllQuestsForDate failed", e);
    }
  }

  @Override
  public void deleteAllForPlayer(UUID uuid) {
    String sql = "DELETE FROM dq_player_quests WHERE uuid = ?";
    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, uuid.toString());
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new DatabaseException("deleteAllForPlayer failed for " + uuid, e);
    }
  }

  @Override
  public int countCompleted(UUID uuid, QuestPeriod period, LocalDate date) {
    String sql =
        """
            SELECT COUNT(*) FROM dq_player_quests
            WHERE uuid = ? AND quest_type = ? AND assigned_date = ?
              AND status IN ('completed', 'claimed')
            """;
    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, uuid.toString());
      ps.setString(2, period.lowerName());
      ps.setString(3, date.toString());
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next() ? rs.getInt(1) : 0;
      }
    } catch (SQLException e) {
      throw new DatabaseException("countCompleted failed", e);
    }
  }

  // ── Маппинг ───────────────────────────────────────────────────────────────

  private ActiveQuest mapRow(ResultSet rs, UUID uuid, QuestDefinition def) throws SQLException {
    long id = rs.getLong("id");
    int progress = rs.getInt("progress");
    QuestStatus status =
        QuestStatus.valueOf(rs.getString("status").toUpperCase(java.util.Locale.ROOT));
    LocalDate assigned = LocalDate.parse(rs.getString("assigned_date"));

    String completedStr = rs.getString("completed_at");
    String claimedStr = rs.getString("claimed_at");
    LocalDateTime completedAt = completedStr != null ? LocalDateTime.parse(completedStr) : null;
    LocalDateTime claimedAt = claimedStr != null ? LocalDateTime.parse(claimedStr) : null;

    return new ActiveQuest(id, uuid, def, progress, status, assigned, completedAt, claimedAt);
  }
}
