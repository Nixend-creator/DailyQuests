package dev.n1xend.dailyquests.player;

import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.exception.DatabaseException;
import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.quest.QuestDefinition;
import java.util.*;
import java.util.concurrent.*;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;

/**
 * Thread-safe кэш активных квестов игроков (стандарт §13, §24).
 *
 * <p>Lifecycle:
 *
 * <ol>
 *   <li>AsyncPlayerPreLoginEvent → {@code startLoading(uuid)}
 *   <li>PlayerJoinEvent → {@code awaitReady(uuid, timeoutSeconds)}
 *   <li>Во время игры → {@code getQuests(uuid)}, {@code updateQuest(quest)}
 *   <li>PlayerQuitEvent → {@code flush(uuid)}
 *   <li>onDisable → {@code flushAll()}
 * </ol>
 */
public class PlayerQuestCache {

  private final DatabaseManager db;
  private final ComponentLogger logger;

  /** Основной кэш: uuid → список активных квестов. */
  private final ConcurrentHashMap<UUID, List<ActiveQuest>> cache = new ConcurrentHashMap<>();

  /** Загрузки в процессе: uuid → future. Для awaitReady. */
  private final ConcurrentHashMap<UUID, CompletableFuture<List<ActiveQuest>>> loading =
      new ConcurrentHashMap<>();

  /** Игроки вышедшие до завершения загрузки — сохранить и не кэшировать. */
  private final Set<UUID> quitDuringLoad = ConcurrentHashMap.newKeySet();

  /** Маппинг определений квестов — нужен для десериализации из БД. */
  private volatile Map<String, QuestDefinition> definitions = Map.of();

  public PlayerQuestCache(DatabaseManager db, ComponentLogger logger) {
    this.db = db;
    this.logger = logger;
  }

  /** Обновить маппинг определений при reload конфига. */
  public void updateDefinitions(Map<String, QuestDefinition> defs) {
    this.definitions = Map.copyOf(defs);
  }

  // ── Lifecycle ─────────────────────────────────────────────────────────────

  /**
   * Начать асинхронную загрузку. Вызывать из AsyncPlayerPreLoginEvent. Даёт фору 1–2с до
   * PlayerJoinEvent.
   */
  public void startLoading(UUID uuid) {
    // Дедупликация двойного join
    if (loading.containsKey(uuid)) return;

    CompletableFuture<List<ActiveQuest>> future =
        CompletableFuture.supplyAsync(
            () -> {
              try {
                return db.quests().loadActiveQuests(uuid, definitions);
              } catch (DatabaseException e) {
                logger.warn(
                    net.kyori.adventure.text.Component.text(
                        "[QuestCache] Failed to load quests for " + uuid + ": " + e.getMessage()));
                return List.of();
              }
            });

    loading.put(uuid, future);
  }

  /**
   * Дождаться завершения загрузки. Вызывать из PlayerJoinEvent (SYNC).
   *
   * @param uuid UUID игрока
   * @param timeoutSeconds таймаут; при истечении — kick игрока (null = пустой список)
   * @return загруженные квесты или пустой список при ошибке
   */
  public List<ActiveQuest> awaitReady(UUID uuid, int timeoutSeconds) {
    CompletableFuture<List<ActiveQuest>> future = loading.remove(uuid);
    if (future == null) {
      // Нет загрузки — загружаем синхронно (fallback)
      logger.warn(
          net.kyori.adventure.text.Component.text(
              "[QuestCache] No preload found for " + uuid + " — loading synchronously"));
      List<ActiveQuest> quests = db.quests().loadActiveQuests(uuid, definitions);
      cache.put(uuid, new CopyOnWriteArrayList<>(quests));
      return quests;
    }

    try {
      List<ActiveQuest> quests = future.get(timeoutSeconds, TimeUnit.SECONDS);
      if (!quitDuringLoad.remove(uuid)) {
        cache.put(uuid, new CopyOnWriteArrayList<>(quests));
      }
      return quests;
    } catch (TimeoutException e) {
      logger.warn(
          net.kyori.adventure.text.Component.text(
              "[QuestCache] Load timeout for " + uuid + " after " + timeoutSeconds + "s"));
      future.cancel(true);
      return List.of();
    } catch (Exception e) {
      logger.warn(
          net.kyori.adventure.text.Component.text(
              "[QuestCache] awaitReady failed for " + uuid + ": " + e.getMessage()));
      return List.of();
    }
  }

  /**
   * Сохранить квесты игрока в БД и убрать из кэша. Вызывать из PlayerQuitEvent (SYNC, перед
   * закрытием пула).
   */
  public void flush(UUID uuid) {
    List<ActiveQuest> quests = cache.remove(uuid);
    quitDuringLoad.add(uuid); // на случай если ещё грузится

    if (quests == null || quests.isEmpty()) return;

    // Синхронное сохранение — мы на PlayerQuitEvent, main thread
    try {
      for (ActiveQuest q : quests) {
        if (!q.status().isTerminal()) {
          db.quests().save(q);
        }
      }
    } catch (DatabaseException e) {
      logger.error(
          net.kyori.adventure.text.Component.text(
              "[QuestCache] Failed to flush quests for " + uuid),
          e);
    }
  }

  /**
   * Сохранить квесты ВСЕХ онлайн-игроков. Вызывать в ShutdownManager ДО закрытия HikariCP пула
   * (стандарт §34 шаг 4).
   */
  public void flushAll() {
    Set<UUID> uuids = new HashSet<>(cache.keySet());
    logger.info(
        net.kyori.adventure.text.Component.text(
            "[QuestCache] Flushing " + uuids.size() + " players..."));
    for (UUID uuid : uuids) {
      flush(uuid);
    }
  }

  // ── Доступ и мутации ─────────────────────────────────────────────────────

  /** Получить список квестов (copy-on-write, безопасно для async чтения). */
  public Optional<List<ActiveQuest>> getQuests(UUID uuid) {
    return Optional.ofNullable(cache.get(uuid));
  }

  /**
   * Обновить конкретный квест в кэше (update-on-write). После — async сохранение в БД через Virtual
   * Thread.
   */
  public void updateQuest(ActiveQuest updated) {
    cache.compute(
        updated.playerUuid(),
        (uuid, list) -> {
          if (list == null) return new CopyOnWriteArrayList<>(List.of(updated));
          List<ActiveQuest> newList = new CopyOnWriteArrayList<>();
          for (ActiveQuest q : list) {
            newList.add(q.id() == updated.id() ? updated : q);
          }
          return newList;
        });

    // Async persist — не блокируем main thread
    Thread.ofVirtual()
        .start(
            () -> {
              try {
                db.quests().save(updated);
              } catch (DatabaseException e) {
                logger.warn(
                    net.kyori.adventure.text.Component.text(
                        "[QuestCache] Async save failed for quest "
                            + updated.id()
                            + ": "
                            + e.getMessage()));
              }
            });
  }

  /** Заменить список квестов целиком (при reset/генерации). */
  public void setQuests(UUID uuid, List<ActiveQuest> quests) {
    cache.put(uuid, new CopyOnWriteArrayList<>(quests));
  }

  /** Инвалидировать кэш игрока (admin /dq reset). */
  public void invalidate(UUID uuid) {
    cache.remove(uuid);
  }

  public boolean isLoaded(UUID uuid) {
    return cache.containsKey(uuid);
  }

  public int cachedPlayerCount() {
    return cache.size();
  }
}
