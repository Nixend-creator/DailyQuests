package dev.n1xend.dailyquests.player;

import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.exception.DatabaseException;
import dev.n1xend.dailyquests.streak.StreakData;
import java.util.*;
import java.util.concurrent.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;

/**
 * Thread-safe кэш streak-данных игроков.
 *
 * <p>Lifecycle идентичен {@link PlayerQuestCache} — загружается параллельно через
 * StructuredTaskScope в AsyncPlayerPreLoginEvent.
 */
public class PlayerStreakCache {

  private final DatabaseManager db;
  private final ComponentLogger logger;

  private final ConcurrentHashMap<UUID, StreakData> cache = new ConcurrentHashMap<>();
  private final ConcurrentHashMap<UUID, CompletableFuture<StreakData>> loading =
      new ConcurrentHashMap<>();
  private final Set<UUID> quitDuringLoad = ConcurrentHashMap.newKeySet();

  // Кэш claimed milestones — loadXXX при старте, не трогать runtime
  private final ConcurrentHashMap<UUID, Set<Integer>> claimedMilestones = new ConcurrentHashMap<>();

  public PlayerStreakCache(DatabaseManager db, ComponentLogger logger) {
    this.db = db;
    this.logger = logger;
  }

  // ── Lifecycle ─────────────────────────────────────────────────────────────

  public void startLoading(UUID uuid) {
    if (loading.containsKey(uuid)) return;

    CompletableFuture<StreakData> future =
        CompletableFuture.supplyAsync(
            () -> {
              StreakData data = db.streaks().load(uuid).orElse(StreakData.fresh(uuid));
              Set<Integer> milestones = db.streaks().loadClaimedMilestones(uuid);
              claimedMilestones.put(uuid, ConcurrentHashMap.newKeySet());
              claimedMilestones.get(uuid).addAll(milestones);
              return data;
            });

    loading.put(uuid, future);
  }

  public StreakData awaitReady(UUID uuid, int timeoutSeconds) {
    CompletableFuture<StreakData> future = loading.remove(uuid);
    if (future == null) {
      StreakData data = db.streaks().load(uuid).orElse(StreakData.fresh(uuid));
      if (!quitDuringLoad.remove(uuid)) cache.put(uuid, data);
      return data;
    }

    try {
      StreakData data = future.get(timeoutSeconds, TimeUnit.SECONDS);
      if (!quitDuringLoad.remove(uuid)) cache.put(uuid, data);
      return data;
    } catch (TimeoutException e) {
      logger.warn(Component.text("[StreakCache] Load timeout for " + uuid));
      future.cancel(true);
      return StreakData.fresh(uuid);
    } catch (Exception e) {
      logger.warn(
          Component.text("[StreakCache] awaitReady failed for " + uuid + ": " + e.getMessage()));
      return StreakData.fresh(uuid);
    }
  }

  public void flush(UUID uuid) {
    StreakData data = cache.remove(uuid);
    claimedMilestones.remove(uuid);
    quitDuringLoad.add(uuid);

    if (data == null) return;
    try {
      db.streaks().save(data);
    } catch (DatabaseException e) {
      logger.error(Component.text("[StreakCache] Failed to flush streak for " + uuid), e);
    }
  }

  public void flushAll() {
    Set<UUID> uuids = new HashSet<>(cache.keySet());
    logger.info(Component.text("[StreakCache] Flushing " + uuids.size() + " players..."));
    for (UUID uuid : uuids) flush(uuid);
  }

  // ── Доступ ───────────────────────────────────────────────────────────────

  public Optional<StreakData> get(UUID uuid) {
    return Optional.ofNullable(cache.get(uuid));
  }

  /** Обновить streak в кэше и async сохранить в БД. */
  public void update(StreakData updated) {
    cache.put(updated.uuid(), updated);
    Thread.ofVirtual()
        .start(
            () -> {
              try {
                db.streaks().save(updated);
              } catch (DatabaseException e) {
                logger.warn(Component.text("[StreakCache] Async save failed: " + e.getMessage()));
              }
            });
  }

  public void invalidate(UUID uuid) {
    cache.remove(uuid);
    claimedMilestones.remove(uuid);
  }

  // ── Milestones ────────────────────────────────────────────────────────────

  public Set<Integer> getClaimedMilestones(UUID uuid) {
    return claimedMilestones.getOrDefault(uuid, Set.of());
  }

  public void markMilestoneClaimed(UUID uuid, int days) {
    claimedMilestones.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet()).add(days);
    Thread.ofVirtual()
        .start(
            () -> {
              try {
                db.streaks().saveMilestoneClaimed(uuid, days);
              } catch (DatabaseException e) {
                logger.warn(
                    Component.text("[StreakCache] Save milestone failed: " + e.getMessage()));
              }
            });
  }

  public boolean isMilestoneClaimed(UUID uuid, int days) {
    return claimedMilestones.getOrDefault(uuid, Set.of()).contains(days);
  }
}
