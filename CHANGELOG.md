# Changelog

All notable changes to DailyQuests are documented here.
Format: [Semantic Versioning](https://semver.org/) — `MAJOR.MINOR.PATCH`

---

## [1.2.0-stable] — 2026-03-05

### Added
- **`RuTranslations.java`** — единая карта русских переводов для всех материалов, блоков
  и мобов. Используется повсеместно: ActionBar, уведомления о выполнении, GUI, награды.
  Покрывает все цели квестов (DIRT, COBBLESTONE, SAND, OAK_LOG...) и предметы наград.

### Fixed
- **ActionBar прогресса**: `Поставить 64x Dirt` → `Поставить 64x Земля` и аналогично для
  всех блоков, предметов и мобов — `kill skeleton 25` → `Убить 25x Скелетов`
- **Уведомление о выполнении**: `Добыть 16x GOLD_ORE` → `Добыть 16x Золотая руда`;
  `4x Gold ingot` → `4x Золотой слиток`
- **GUI**: ANY-квест (`weekly_place_1000`) показывал пустое поле → теперь `любых`
- **Руды в незере/глубинном сланце**: `NETHER_GOLD_ORE`, `DEEPSLATE_IRON_ORE` и т.д.
  засчитываются для квестов на базовую руду (`GOLD_ORE`, `IRON_ORE`)
- **`NotificationService`**: убраны дублирующие вызовы с сырыми ID квестов

### Changed
- Все строковые форматирования материалов/мобов централизованы в `RuTranslations`
- `QuestService.formatMaterial()` / `formatEntityType()` / `formatRaw()` → `RuTranslations`
- `QuestGui.questTitleString()` больше не возвращает `???` для названий целей

---

## [Unreleased / dev]

### Fixed
- **GUI не открывалась** — `QuestGui.open()` вызывался в async-потоке Cloud Commands;
  теперь обёрнут в `Bukkit.getScheduler().runTask()` (main thread required for Bukkit inventory API)
- **StreakCache: `awaitReady` / `Async save failed`** — SQLite HikariCP pool=1 вызывал
  конкуренцию соединений между async load и async save;
  исправлено: pool=4, `connectionTimeout=5s`, `busy_timeout=5000ms`
- **`IllegalFormatConversionException` при старте** — баг приоритета операторов в
  `StartupTimer.printSummary()`: `.formatted()` применялся только к хвосту строки, а не ко
  всему формату; исправлено добавлением скобок
- **`Unsupported Database: SQLite 3.49`** — Flyway 11.x убрал встроенную поддержку SQLite
  в закрытый артефакт; заменено на прямое исполнение SQL через JDBC (`V1__init.sql`)
- **Версия `${version}` в логах** — не настроен `processResources`; добавлен `expand()` в
  `build.gradle.kts` для подстановки `pluginVersion` в `paper-plugin.yml`
- **Тесты: `UnnecessaryStubbingException`** — stubbing в `@BeforeEach` не использовался
  частью тестов; добавлена аннотация `@MockitoSettings(strictness = Strictness.LENIENT)`
- **Тесты: `Cannot mock/spy class`** — Mockito subclass maker не может мокать `final`
  классы; убран модификатор `final` с `DatabaseManager`, `RewardService`, `LanguageManager`,
  `PlayerQuestCache`, `PlayerStreakCache`
- **Тесты: `Failed to load JUnit Platform`** — Gradle 9 требует явного объявления
  `testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")`
- **Тесты: `NoClassDefFoundError` (Mockito)** — добавлен `mockito-subclass` артефакт и файл
  `src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`
- **SpotBugs: 67 предупреждений** — исправлены кодом (NP, RCN, BC, DM_CONVERT_CASE,
  RV, REC, UrF, UWF и др.) + добавлен `spotbugs-exclude.xml` для обоснованных исключений
- **SpotBugs: `RV_RETURN_VALUE_IGNORED`** — `DatabaseManager.configureSqlite()`:
  возвращаемое значение `mkdirs()` теперь проверяется с логированием предупреждения
- **SpotBugs: `UWF_FIELD_NOT_INITIALIZED_IN_CONSTRUCTOR`** — `QuestGui.clockTask`
  инициализирован явно в `= null`; в лямбде добавлена null-safe отмена задачи
- **`no such table: dq_player_streaks`** — SQLite использовал относительный путь
  `plugins/DailyQuests/data.db` зависящий от рабочей директории JVM (не совпадает с папкой сервера);
  исправлено на абсолютный путь через `getDataFolder()`. Также: sqlite-jdbc игнорирует
  URL-параметры через HikariCP — PRAGMA WAL переведён в `connectionInitSql`, остальные
  (`synchronous`, `foreign_keys`, `busy_timeout`) применяются в `migrateSqlite()` напрямую
- **0 квестов загружается** — `YamlConfiguration.getList()` возвращает `List<Map<String,Object>>`,
  а не `List<ConfigurationSection>`; исправлено через `getMapList()` + рекурсивный `mapToSection()`
  с `createSection()` для вложенных map (иначе `getConfigurationSection("rewards")` возвращал null)
- **Счётчик времени в GUI не обновлялся** — countdown считался один раз при `populate()`;
  исправлено: `open()` запускает `BukkitTask` который вызывает `refresh()` каждую секунду
- **SQLite прагмы не применялись** — `addDataSourceProperty()` не работает надёжно с sqlite-jdbc;
  исправлено: прагмы переданы через URL-параметры (`?journal_mode=WAL&busy_timeout=5000...`)
- **`BC_VACUOUS_INSTANCEOF`** — `KillListener`: заменён `instanceof Player p` на явный
  null-check (getKiller() возвращает @Nullable)
- **`NP_NULL_ON_SOME_PATH`** — `ConfigManager.loadPeriod/loadQuests`: добавлены null-guard
  после `cfg.getList()`; `ItemBuilder.appendLore`: убран двойной вызов `meta.lore()`
- **Cloud Commands `cloud-core` версия** — исправлена версия с `2.0.0-beta.10` на `2.0.0`

### Changed
- SQLite HikariCP pool: `maxPoolSize` 1 → 4 (WAL поддерживает конкурентные читатели)
- SQLite `connectionTimeout`: 30 000ms → 5 000ms (fail fast, не блокировать server thread)

---

## [0.1.0] — первый рабочий билд

### Added
- Ежедневные и еженедельные квесты (KILL, MINE, PLACE, CRAFT, WALK)
- Система streak с milestones и наградами
- GUI квестов (`/dq`) — 6 рядов, daily + weekly + streak слот
- Команды: `/dq`, `/dq claim [id]`, `/dq streak`, `/dq reload`, `/dq reset <player>`
- Поддержка SQLite (default) и MySQL
- PlaceholderAPI интеграция: `%dq_streak%`, `%dq_quests_done%`
- Vault/VaultUnlocked интеграция для денежных наград
- HikariCP + Flyway (MySQL) / прямой JDBC (SQLite)
- Caffeine кэш для квестов и streak
- Локализация: `en`, `ru`
- SpotBugs + Spotless + JaCoCo в build pipeline
- VersionInfo генерация через Gradle
