package dev.n1xend.dailyquests.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.database.impl.SqlQuestRepository;
import dev.n1xend.dailyquests.database.impl.SqlStreakRepository;
import dev.n1xend.dailyquests.database.repository.QuestRepository;
import dev.n1xend.dailyquests.database.repository.StreakRepository;
import dev.n1xend.dailyquests.exception.DatabaseException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Logger;
import org.flywaydb.core.Flyway;

/**
 * Управляет пулом соединений HikariCP и миграциями схемы.
 *
 * <p>Порядок: {@code connect()} → {@code migrate()} → использование репозиториев. При выключении:
 * {@code close()} — ТОЛЬКО после {@code cache.flushAll()}.
 *
 * <h3>SQLite + HikariCP — важные детали</h3>
 *
 * <ul>
 *   <li>connectionInitSql должен содержать ОДНУ команду (sqlite-jdbc не поддерживает
 *       ";"-разделение)
 *   <li>Миграция выполняется ЧЕРЕЗ пул (не через DriverManager) — гарантирует один файл БД
 *   <li>После DDL выполняется WAL checkpoint — все соединения пула видят новые таблицы
 *   <li>maximumPoolSize=1 для SQLite — файл не поддерживает параллельную запись
 * </ul>
 */
public class DatabaseManager {

  private final ConfigRoot.DatabaseConfig config;
  private final Logger logger;
  private final File dataFolder;

  private HikariDataSource dataSource = null;
  private QuestRepository questRepository = null;
  private StreakRepository streakRepository = null;

  public DatabaseManager(ConfigRoot root, Logger logger, File dataFolder) {
    this.config = root.database();
    this.logger = logger;
    this.dataFolder = dataFolder;
  }

  // ── Lifecycle ──────────────────────────────────────────────────────────────

  /** Создать пул соединений. Вызывать до migrate(). */
  public void connect() {
    HikariConfig hk = new HikariConfig();

    if ("sqlite".equalsIgnoreCase(config.type())) {
      configureSqlite(hk);
    } else {
      configureMysql(hk);
    }

    try {
      dataSource = new HikariDataSource(hk);
      logger.info("[DB] Pool created: type=" + config.type());
    } catch (Exception e) {
      throw new DatabaseException("Failed to create HikariCP pool: " + e.getMessage(), e);
    }

    questRepository = new SqlQuestRepository(this);
    streakRepository = new SqlStreakRepository(this);
  }

  /**
   * Применить миграции схемы.
   *
   * <p>SQLite: DDL выполняется через пул (гарантирует тот же файл БД). После DDL — WAL checkpoint
   * чтобы все соединения пула увидели таблицы. MySQL: Flyway.
   */
  public void migrate() {
    if ("sqlite".equalsIgnoreCase(config.type())) {
      migrateSqlite();
    } else {
      migrateMySQL();
    }
  }

  /**
   * SQLite migration через пул — не через DriverManager.
   *
   * <p>Использование DriverManager создавало отдельное соединение вне пула. В WAL-режиме это
   * приводило к тому, что пул держал snapshot до DDL и не видел созданные таблицы. Теперь DDL
   * выполняется в том же пуле.
   */
  private void migrateSqlite() {
    String script = loadResource("db/migration/sqlite/V1__init.sql");
    logger.info("[DB] Applying SQLite migrations via pool...");

    try (Connection c = dataSource.getConnection();
        Statement st = c.createStatement()) {

      // busy_timeout — отдельно от connectionInitSql (sqlite-jdbc не поддерживает ";" в одной
      // строке)
      st.execute("PRAGMA busy_timeout = 5000");
      st.execute("PRAGMA foreign_keys = ON");
      st.execute("PRAGMA synchronous = NORMAL");

      // Каждый DDL-оператор — отдельный execute (безопасно, все IF NOT EXISTS — идемпотентны)
      int count = 0;
      for (String rawSql : script.split(";")) {
        // Убрать inline-комментарии (-- ...) и пустые строки
        StringBuilder sb = new StringBuilder();
        for (String line : rawSql.split("\n")) {
          String trimmedLine = line.stripTrailing();
          int commentIdx = trimmedLine.indexOf("--");
          if (commentIdx >= 0) trimmedLine = trimmedLine.substring(0, commentIdx);
          if (!trimmedLine.isBlank()) sb.append(trimmedLine).append("\n");
        }
        String sql = sb.toString().strip();
        if (sql.isEmpty()) continue;

        st.execute(sql);
        count++;
        logger.fine(
            "[DB] Applied: "
                + sql.substring(0, Math.min(sql.length(), 60)).replace("\n", " ")
                + "...");
      }

      // WAL checkpoint — принудительно сбросить WAL в основной файл.
      // Гарантирует что все соединения пула увидят созданные таблицы.
      st.execute("PRAGMA wal_checkpoint(TRUNCATE)");

      logger.info("[DB] SQLite migrations OK — " + count + " statements applied.");

    } catch (SQLException e) {
      throw new DatabaseException("SQLite migration failed: " + e.getMessage(), e);
    }
  }

  private void migrateMySQL() {
    try {
      Flyway.configure()
          .dataSource(dataSource)
          .locations("classpath:db/migration")
          .baselineOnMigrate(true)
          .validateOnMigrate(true)
          .load()
          .migrate();
      logger.info("[DB] Flyway migrations applied (MySQL)");
    } catch (Exception e) {
      throw new DatabaseException("Flyway migration failed: " + e.getMessage(), e);
    }
  }

  private String loadResource(String path) {
    try (InputStream is = getClass().getClassLoader().getResourceAsStream(path)) {
      if (is == null) throw new DatabaseException("Migration resource not found: " + path, null);
      return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new DatabaseException("Failed to read migration resource: " + path, e);
    }
  }

  public void close() {
    if (dataSource != null && !dataSource.isClosed()) {
      dataSource.close();
      logger.info("[DB] HikariCP pool closed");
    }
  }

  // ── Connection access ──────────────────────────────────────────────────────

  public Connection getConnection() {
    try {
      return dataSource.getConnection();
    } catch (SQLException e) {
      throw new DatabaseException("Failed to acquire connection from pool", e);
    }
  }

  public boolean isConnected() {
    return dataSource != null && !dataSource.isClosed();
  }

  // ── Repositories ───────────────────────────────────────────────────────────

  public QuestRepository quests() {
    if (questRepository == null)
      throw new IllegalStateException("DB not connected. Call connect() first.");
    return questRepository;
  }

  public StreakRepository streaks() {
    if (streakRepository == null)
      throw new IllegalStateException("DB not connected. Call connect() first.");
    return streakRepository;
  }

  // ── HikariCP configuration ─────────────────────────────────────────────────

  private void configureMysql(HikariConfig hk) {
    hk.setJdbcUrl(
        "jdbc:mysql://%s:%d/%s?useUnicode=true&characterEncoding=utf8&autoReconnect=true"
            .formatted(config.host(), config.port(), config.name()));
    hk.setUsername(config.username());
    hk.setPassword(config.password());
    hk.setMaximumPoolSize(config.poolSize());
    hk.setConnectionTimeout(config.connectionTimeout());
    hk.setIdleTimeout(config.idleTimeout());
    hk.setMaxLifetime(config.maxLifetime());
    hk.setLeakDetectionThreshold(config.leakDetectionThreshold());
    hk.setPoolName("DailyQuests-MySQL");
    hk.addDataSourceProperty("cachePrepStmts", "true");
    hk.addDataSourceProperty("prepStmtCacheSize", "250");
    hk.addDataSourceProperty("useServerPrepStmts", "true");
  }

  private void configureSqlite(HikariConfig hk) {
    File dbFile = new File(dataFolder, "data.db");
    File parent = dbFile.getParentFile();
    if (parent != null && !parent.exists() && !parent.mkdirs()) {
      logger.warning("[DB] Could not create data directory: " + parent.getAbsolutePath());
    }

    String absPath = dbFile.getAbsolutePath();
    logger.info("[DB] SQLite file: " + absPath);

    hk.setJdbcUrl("jdbc:sqlite:" + absPath);
    // SQLite не поддерживает параллельную запись — один writer, остальные ждут
    hk.setMaximumPoolSize(1);
    hk.setConnectionTimeout(10_000);
    hk.setPoolName("DailyQuests-SQLite");
    // ВАЖНО: одна команда на строку — sqlite-jdbc не поддерживает ";" внутри connectionInitSql
    hk.setConnectionInitSql("PRAGMA journal_mode = WAL");
  }
}
