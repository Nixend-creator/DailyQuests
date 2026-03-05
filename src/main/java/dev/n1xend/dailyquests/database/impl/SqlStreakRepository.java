package dev.n1xend.dailyquests.database.impl;

import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.database.repository.StreakRepository;
import dev.n1xend.dailyquests.exception.DatabaseException;
import dev.n1xend.dailyquests.streak.StreakData;
import java.sql.*;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * SQL-реализация репозитория streak. UPSERT-логика совместима с MySQL (INSERT ... ON DUPLICATE KEY)
 * и SQLite (INSERT OR REPLACE).
 */
public final class SqlStreakRepository implements StreakRepository {

  private final DatabaseManager db;

  public SqlStreakRepository(DatabaseManager db) {
    this.db = db;
  }

  @Override
  public Optional<StreakData> load(UUID uuid) {
    String sql =
        """
            SELECT current_streak, longest_streak, last_login_date, grace_used
            FROM dq_player_streaks
            WHERE uuid = ?
            """;

    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {

      ps.setString(1, uuid.toString());

      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) return Optional.empty();

        int current = rs.getInt("current_streak");
        int longest = rs.getInt("longest_streak");
        String dateStr = rs.getString("last_login_date");
        boolean grace = rs.getInt("grace_used") == 1;
        LocalDate loginDate = dateStr != null ? LocalDate.parse(dateStr) : null;

        return Optional.of(new StreakData(uuid, current, longest, loginDate, grace));
      }

    } catch (SQLException e) {
      throw new DatabaseException("load streak failed for " + uuid, e);
    }
  }

  @Override
  public void save(StreakData data) {
    // Используем стандарт-нейтральный UPSERT через DELETE+INSERT в транзакции
    // (совместимо и с MySQL, и с SQLite без диалектов)
    String deleteSql = "DELETE FROM dq_player_streaks WHERE uuid = ?";
    String insertSql =
        """
            INSERT INTO dq_player_streaks
                (uuid, current_streak, longest_streak, last_login_date, grace_used)
            VALUES (?, ?, ?, ?, ?)
            """;

    try (Connection c = db.getConnection()) {
      c.setAutoCommit(false);
      try {
        try (PreparedStatement del = c.prepareStatement(deleteSql)) {
          del.setString(1, data.uuid().toString());
          del.executeUpdate();
        }
        try (PreparedStatement ins = c.prepareStatement(insertSql)) {
          ins.setString(1, data.uuid().toString());
          ins.setInt(2, data.currentStreak());
          ins.setInt(3, data.longestStreak());
          ins.setString(4, data.lastLoginDate() != null ? data.lastLoginDate().toString() : null);
          ins.setInt(5, data.graceUsed() ? 1 : 0);
          ins.executeUpdate();
        }
        c.commit();
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    } catch (SQLException e) {
      throw new DatabaseException("save streak failed for " + data.uuid(), e);
    }
  }

  @Override
  public void deleteAllForPlayer(UUID uuid) {
    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement("DELETE FROM dq_player_streaks WHERE uuid = ?")) {
      ps.setString(1, uuid.toString());
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new DatabaseException("deleteAllForPlayer streak failed for " + uuid, e);
    }
  }

  // ── Milestones ────────────────────────────────────────────────────────────

  @Override
  public Set<Integer> loadClaimedMilestones(UUID uuid) {
    String sql = "SELECT milestone_days FROM dq_streak_milestones_claimed WHERE uuid = ?";
    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, uuid.toString());
      try (ResultSet rs = ps.executeQuery()) {
        Set<Integer> result = new HashSet<>();
        while (rs.next()) result.add(rs.getInt("milestone_days"));
        return result;
      }
    } catch (SQLException e) {
      throw new DatabaseException("loadClaimedMilestones failed for " + uuid, e);
    }
  }

  @Override
  public void saveMilestoneClaimed(UUID uuid, int milestoneDays) {
    String sql =
        """
            INSERT INTO dq_streak_milestones_claimed (uuid, milestone_days)
            VALUES (?, ?)
            """;
    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, uuid.toString());
      ps.setInt(2, milestoneDays);
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new DatabaseException("saveMilestoneClaimed failed for " + uuid, e);
    }
  }

  @Override
  public void deleteMilestonesForPlayer(UUID uuid) {
    String sql = "DELETE FROM dq_streak_milestones_claimed WHERE uuid = ?";
    try (Connection c = db.getConnection();
        PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, uuid.toString());
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new DatabaseException("deleteMilestones failed for " + uuid, e);
    }
  }
}
