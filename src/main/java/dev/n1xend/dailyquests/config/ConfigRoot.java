package dev.n1xend.dailyquests.config;

import dev.n1xend.dailyquests.exception.ConfigException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Иммутабельная типобезопасная конфигурация через Records (стандарт §19).
 *
 * <p>Использование: {@code ConfigRoot cfg = ConfigRoot.load(getConfig());} <br>
 * Доступ: {@code cfg.database().host()} — НЕ {@code cfg.getString("database.host")}
 *
 * <p>[!] Пароли не логировать. toString() маскирует password.
 */
public record ConfigRoot(
    String language,
    int configVersion,
    QuestsConfig quests,
    StreakConfig streak,
    DatabaseConfig database,
    RewardsConfig rewards,
    DebugConfig debug) {

  private static final Set<String> SUPPORTED_LANGUAGES = Set.of("en", "ru");
  private static final Set<String> SUPPORTED_DB_TYPES = Set.of("mysql", "sqlite");

  /** Загрузить и провалидировать конфиг. Бросает {@link ConfigException} если есть ошибки. */
  public static ConfigRoot load(FileConfiguration cfg) {
    ConfigRoot root =
        new ConfigRoot(
            cfg.getString("language", "en"),
            cfg.getInt("config-version", 1),
            QuestsConfig.load(cfg),
            StreakConfig.load(cfg),
            DatabaseConfig.load(cfg),
            RewardsConfig.load(cfg),
            DebugConfig.load(cfg));

    root.validate();
    return root;
  }

  /** Собрать ВСЕ ошибки валидации перед броском (стандарт §19). */
  private void validate() {
    List<String> errors = new ArrayList<>();

    if (!SUPPORTED_LANGUAGES.contains(language)) {
      errors.add("language must be one of " + SUPPORTED_LANGUAGES + ", got: " + language);
    }
    if (!SUPPORTED_DB_TYPES.contains(database.type())) {
      errors.add(
          "database.type must be one of " + SUPPORTED_DB_TYPES + ", got: " + database.type());
    }
    if (database.poolSize() < 1 || database.poolSize() > 50) {
      errors.add("database.pool-size must be 1–50, got: " + database.poolSize());
    }
    if (quests.dailyCount() < 1 || quests.dailyCount() > 10) {
      errors.add("quests.daily-count must be 1–10, got: " + quests.dailyCount());
    }
    if (quests.weeklyCount() < 1 || quests.weeklyCount() > 5) {
      errors.add("quests.weekly-count must be 1–5, got: " + quests.weeklyCount());
    }

    if (!errors.isEmpty()) {
      throw new ConfigException("config.yml", String.join("; ", errors));
    }
  }

  // ── Nested records ──────────────────────────────────────────────────────────

  public record QuestsConfig(int dailyCount, int weeklyCount, boolean naturalBlocksOnly) {
    static QuestsConfig load(FileConfiguration cfg) {
      return new QuestsConfig(
          cfg.getInt("quests.daily-count", 3),
          cfg.getInt("quests.weekly-count", 2),
          cfg.getBoolean("quests.natural-blocks-only", true));
    }
  }

  public record StreakConfig(int gracePeriod, int warningMinutesBeforeMidnight) {
    static StreakConfig load(FileConfiguration cfg) {
      return new StreakConfig(
          cfg.getInt("streak.grace-period", 1),
          cfg.getInt("streak.warning-minutes-before-midnight", 30));
    }
  }

  public record DatabaseConfig(
      String type,
      String host,
      int port,
      String name,
      String username,
      String password,
      int poolSize,
      long connectionTimeout,
      long idleTimeout,
      long maxLifetime,
      long leakDetectionThreshold) {

    static DatabaseConfig load(FileConfiguration cfg) {
      return new DatabaseConfig(
          cfg.getString("database.type", "sqlite"),
          cfg.getString("database.host", "localhost"),
          cfg.getInt("database.port", 3306),
          cfg.getString("database.name", "dailyquests"),
          cfg.getString("database.username", "root"),
          cfg.getString("database.password", ""),
          cfg.getInt("database.pool-size", 10),
          cfg.getLong("database.connection-timeout", 30_000),
          cfg.getLong("database.idle-timeout", 600_000),
          cfg.getLong("database.max-lifetime", 1_800_000),
          cfg.getLong("database.leak-detection-threshold", 60_000));
    }

    /** [!] Маскируем пароль — никогда не логировать в открытом виде. */
    @Override
    public String toString() {
      return "DatabaseConfig[type=%s, host=%s, port=%d, name=%s, username=%s, password=*****, poolSize=%d]"
          .formatted(type, host, port, name, username, poolSize);
    }
  }

  public record RewardsConfig(boolean useVault) {
    static RewardsConfig load(FileConfiguration cfg) {
      return new RewardsConfig(cfg.getBoolean("rewards.use-vault", true));
    }
  }

  public record DebugConfig(boolean enabled, String level) {
    static DebugConfig load(FileConfiguration cfg) {
      return new DebugConfig(
          cfg.getBoolean("debug.enabled", false), cfg.getString("debug.level", "BASIC"));
    }
  }
}
