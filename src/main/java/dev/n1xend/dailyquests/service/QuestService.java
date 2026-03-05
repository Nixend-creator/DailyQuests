package dev.n1xend.dailyquests.service;

import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.event.QuestClaimedEvent;
import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.quest.QuestDefinition;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import dev.n1xend.dailyquests.quest.QuestResult;
import dev.n1xend.dailyquests.quest.QuestType;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Центральная бизнес-логика квестов.
 *
 * <p>Все публичные методы thread-safe: читают/пишут кэш (ConcurrentHashMap). Bukkit API
 * (sendMessage, titles) вызывается только через main-thread callback.
 */
public final class QuestService {

  private final PlayerQuestCache questCache;
  private final DatabaseManager db;
  private final RewardService rewardService;
  private final ComponentLogger logger;
  private final ConfigRoot config;

  /** Все определения квестов (volatile map, обновляется при reload). */
  private volatile Map<String, QuestDefinition> allDefinitions = Map.of();

  private volatile List<QuestDefinition> dailyPool = List.of();
  private volatile List<QuestDefinition> weeklyPool = List.of();

  /** Shared RNG — reused across calls to avoid DMI_RANDOM_USED_ONLY_ONCE. */
  private final java.util.Random rng = new java.util.Random();

  public QuestService(
      PlayerQuestCache questCache,
      DatabaseManager db,
      RewardService rewardService,
      ComponentLogger logger,
      ConfigRoot config) {
    this.questCache = questCache;
    this.db = db;
    this.rewardService = rewardService;
    this.logger = logger;
    this.config = config;
  }

  // ── Загрузка определений ─────────────────────────────────────────────────

  /** Обновить пул квестов при старте или /dq reload. */
  public void loadDefinitions(Map<String, QuestDefinition> definitions) {
    Map<String, QuestDefinition> all = Map.copyOf(definitions);
    this.allDefinitions = all;
    this.dailyPool = all.values().stream().filter(d -> d.period() == QuestPeriod.DAILY).toList();
    this.weeklyPool = all.values().stream().filter(d -> d.period() == QuestPeriod.WEEKLY).toList();
    questCache.updateDefinitions(all);
    logger.info(
        Component.text(
                "[Quests] Loaded: daily=%d, weekly=%d"
                    .formatted(dailyPool.size(), weeklyPool.size()))
            .color(NamedTextColor.GRAY));
  }

  public Map<String, QuestDefinition> getAllDefinitions() {
    return allDefinitions;
  }

  // ── Генерация квестов ────────────────────────────────────────────────────

  /**
   * Сгенерировать и назначить квесты игроку если у него нет активных на сегодня. Вызывается из
   * PlayerJoinEvent (SYNC) и при reset-е.
   */
  public List<ActiveQuest> generateIfNeeded(UUID uuid, LocalDate today) {
    List<ActiveQuest> existing = questCache.getQuests(uuid).orElse(List.of());

    boolean hasDaily =
        existing.stream()
            .anyMatch(
                q ->
                    q.definition().period() == QuestPeriod.DAILY
                        && q.assignedDate().equals(today)
                        && !q.isExpired());
    boolean hasWeekly =
        existing.stream()
            .anyMatch(
                q ->
                    q.definition().period() == QuestPeriod.WEEKLY
                        && isCurrentWeek(q.assignedDate(), today)
                        && !q.isExpired());

    List<ActiveQuest> all = new ArrayList<>(existing);
    LocalDate weekStart = today.with(DayOfWeek.MONDAY);

    if (!hasDaily) {
      List<ActiveQuest> daily =
          generateQuests(uuid, dailyPool, config.quests().dailyCount(), today);
      all.addAll(daily);
    }
    if (!hasWeekly) {
      List<ActiveQuest> weekly =
          generateQuests(uuid, weeklyPool, config.quests().weeklyCount(), weekStart);
      all.addAll(weekly);
    }

    questCache.setQuests(uuid, all);
    return all;
  }

  private List<ActiveQuest> generateQuests(
      UUID uuid, List<QuestDefinition> pool, int count, LocalDate date) {
    if (pool.isEmpty()) return List.of();
    List<QuestDefinition> selected = weightedSample(pool, count);
    List<ActiveQuest> result = new ArrayList<>();
    for (QuestDefinition def : selected) {
      ActiveQuest quest = ActiveQuest.create(uuid, def, date);
      ActiveQuest saved = db.quests().save(quest);
      result.add(saved);
    }
    return result;
  }

  /** Взвешенная выборка N квестов без повторений по difficulty.weight(). */
  private List<QuestDefinition> weightedSample(List<QuestDefinition> pool, int count) {
    List<QuestDefinition> remaining = new ArrayList<>(pool);
    List<QuestDefinition> result = new ArrayList<>();
    int need = Math.min(count, remaining.size());
    while (result.size() < need && !remaining.isEmpty()) {
      int total = remaining.stream().mapToInt(d -> d.difficulty().weight()).sum();
      int roll = rng.nextInt(total);
      int cumul = 0;
      QuestDefinition chosen = remaining.get(remaining.size() - 1);
      for (QuestDefinition d : remaining) {
        cumul += d.difficulty().weight();
        if (roll < cumul) {
          chosen = d;
          break;
        }
      }
      result.add(chosen);
      remaining.remove(chosen);
    }
    return result;
  }

  // ── Прогресс ─────────────────────────────────────────────────────────────

  /**
   * Инкрементировать прогресс подходящих квестов. Thread-safe — вызывать из листенеров (main thread
   * или async).
   *
   * @param uuid UUID игрока
   * @param type тип события
   * @param target имя цели (EntityType.name(), Material.name() или "ANY")
   * @param delta инкремент
   */
  public List<QuestResult.Progress> incrementProgress(
      UUID uuid, QuestType type, String target, int delta) {
    Optional<List<ActiveQuest>> opt = questCache.getQuests(uuid);
    if (opt.isEmpty()) return List.of();

    List<QuestResult.Progress> results = new ArrayList<>();
    for (ActiveQuest quest : opt.get()) {
      if (!quest.isActive()) continue;
      if (quest.definition().type() != type) continue;
      if (!quest.definition().matchesTarget(target)) continue;

      ActiveQuest updated = quest.withProgressAdded(delta);
      boolean justCompleted = updated.isCompleted() && !quest.isCompleted();

      questCache.updateQuest(updated);
      results.add(new QuestResult.Progress(updated, justCompleted));
    }
    return results;
  }

  /**
   * Автоматически выдать награду при завершении квеста. Вызывать с main thread после
   * incrementProgress() вернул justCompleted=true.
   */

  /**
   * Красивое название квеста для ActionBar. Пример: "Убить 25x SKELETON" → "Убить 25x скелетов" Для
   * ActionBar используем строку (не Component) — lang.component() всё равно парсит.
   */
  public String getQuestDisplayTitle(dev.n1xend.dailyquests.quest.ActiveQuest quest) {
    String targetName =
        dev.n1xend.dailyquests.util.RuTranslations.target(quest.definition().targetRaw());
    return switch (quest.definition().type()) {
      case KILL -> "Убить " + quest.definition().amount() + "x " + targetName;
      case MINE -> "Добыть " + quest.definition().amount() + "x " + targetName;
      case PLACE -> "Поставить " + quest.definition().amount() + "x " + targetName;
      case CRAFT -> "Скрафтить " + quest.definition().amount() + "x " + targetName;
      case WALK -> "Пройти " + quest.definition().amount() + " блоков";
    };
  }

  // formatEntityType и formatRaw заменены на RuTranslations.target() / .entity() / .material()

  /** Красивое описание награды для чата. Пример: "+300 опыта, +$150, 8x Iron Ingot" */
  public String getRewardSummary(dev.n1xend.dailyquests.quest.Reward r) {
    var parts = new java.util.ArrayList<String>();
    if (r.hasExp()) parts.add("+" + r.exp() + " опыта");
    if (r.hasMoney()) parts.add("+$" + String.format("%.0f", r.money()));
    for (var item : r.items()) parts.add(item.amount() + "x " + item.material().name());
    return String.join(", ", parts);
  }

  /**
   * Отправить игроку красивое уведомление о завершении квеста. Вызывается из listener-ов ПОСЛЕ
   * autoClaimOnComplete(). Показывает: заголовок, название квеста, полученные награды.
   */
  public void notifyQuestComplete(
      Player player,
      dev.n1xend.dailyquests.quest.ActiveQuest quest,
      dev.n1xend.dailyquests.quest.Reward reward) {
    var mm = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage();
    boolean isDaily = quest.definition().period() == dev.n1xend.dailyquests.quest.QuestPeriod.DAILY;

    // Title на экране
    player.showTitle(
        net.kyori.adventure.title.Title.title(
            mm.deserialize(
                isDaily ? "<yellow><bold>☀ ДНЕВНОЙ КВЕСТ!" : "<aqua><bold>✦ ЕЖЕНЕДЕЛЬНЫЙ КВЕСТ!"),
            mm.deserialize("<green>✔ Выполнен! Награда получена."),
            net.kyori.adventure.title.Title.Times.times(
                java.time.Duration.ofMillis(200),
                java.time.Duration.ofSeconds(3),
                java.time.Duration.ofMillis(500))));

    // Сообщения в чат
    player.sendMessage(mm.deserialize("<dark_gray>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    player.sendMessage(
        mm.deserialize(
            (isDaily ? "<yellow>☀ <bold>Дневной" : "<aqua>✦ <bold>Еженедельный")
                + "</bold> <white>квест выполнен!</white>"));

    // Тип квеста (используем translateable key для мобов/блоков)
    player.sendMessage(mm.deserialize("<gray>Квест: <white>" + questTypeDescription(quest)));

    // Награда
    if (reward.hasExp() || reward.hasMoney() || reward.hasItems()) {
      player.sendMessage(mm.deserialize("<gold>Получено:"));
      if (reward.hasExp())
        player.sendMessage(mm.deserialize("<gray>  • <green>+" + reward.exp() + " <white>опыта"));
      if (reward.hasMoney())
        player.sendMessage(
            mm.deserialize("<gray>  • <gold>+$" + String.format("%.0f", reward.money())));
      for (var item : reward.items())
        player.sendMessage(
            mm.deserialize(
                "<gray>  • <aqua>"
                    + item.amount()
                    + "x <white>"
                    + formatMaterial(item.material())));
    }
    player.sendMessage(mm.deserialize("<dark_gray>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
  }

  private String questTypeDescription(dev.n1xend.dailyquests.quest.ActiveQuest q) {
    return getQuestDisplayTitle(q);
  }

  private String formatMaterial(org.bukkit.Material mat) {
    return dev.n1xend.dailyquests.util.RuTranslations.material(mat);
  }

  /** Автовыдача награды при завершении квеста — вызывается из listener-ов. */
  public void autoClaimOnComplete(Player player, ActiveQuest quest) {
    claimReward(player, quest.definition().id());
  }

  // ── Claim ─────────────────────────────────────────────────────────────────

  /**
   * Попытаться получить награду за квест. [!] Вызывать ТОЛЬКО с main thread — Bukkit inventory API.
   */
  public QuestResult claimReward(Player player, String questId) {
    UUID uuid = player.getUniqueId();
    Optional<List<ActiveQuest>> opt = questCache.getQuests(uuid);
    if (opt.isEmpty()) return new QuestResult.NotFound(uuid, questId);

    Optional<ActiveQuest> found =
        opt.get().stream().filter(q -> q.definition().id().equals(questId)).findFirst();
    if (found.isEmpty()) return new QuestResult.NotFound(uuid, questId);

    ActiveQuest quest = found.get();
    if (quest.isClaimed()) return new QuestResult.AlreadyClaimed(quest);
    if (!quest.isCompleted()) return new QuestResult.NotCompleted(quest);

    // QuestClaimedEvent: listeners can modify or suppress the reward
    QuestClaimedEvent claimEv = new QuestClaimedEvent(player, quest, quest.definition().reward());
    Bukkit.getPluginManager().callEvent(claimEv);
    if (claimEv.isCancelled()) return new QuestResult.NotCompleted(quest);

    rewardService.give(player, claimEv.getReward());
    ActiveQuest claimed = quest.withClaimed();
    questCache.updateQuest(claimed);
    return new QuestResult.Claimed(claimed);
  }

  /**
   * Abandon a quest — resets progress and removes from cache. Player can pick up a new quest on
   * next generateIfNeeded() call. Called from QuestGui right-click on ACTIVE quest.
   */
  public void abandonQuest(UUID uuid, String questId) {
    Optional<List<ActiveQuest>> opt = questCache.getQuests(uuid);
    if (opt.isEmpty()) return;

    List<ActiveQuest> quests = opt.get();
    Optional<ActiveQuest> found =
        quests.stream()
            .filter(q -> q.definition().id().equals(questId) && q.isActive())
            .findFirst();
    if (found.isEmpty()) return;

    // Persist the expired state, then remove from active cache so a new quest is generated
    ActiveQuest expired = found.get().withExpired();
    questCache.updateQuest(expired);

    List<ActiveQuest> withoutAbandoned =
        quests.stream()
            .filter(q -> !q.definition().id().equals(questId))
            .collect(java.util.stream.Collectors.toList());
    questCache.setQuests(uuid, withoutAbandoned);

    // Regenerate quests to fill the slot
    generateIfNeeded(uuid, java.time.LocalDate.now());
  }

  // ── Reset ─────────────────────────────────────────────────────────────────

  /** Сбросить daily-квесты онлайн-игрока. Вызывается из ResetService при наступлении 00:00. */
  public void resetDailyForPlayer(UUID uuid, LocalDate today) {
    Optional<List<ActiveQuest>> opt = questCache.getQuests(uuid);
    if (opt.isEmpty()) return;

    LocalDate yesterday = today.minusDays(1);
    List<ActiveQuest> updated =
        opt.get().stream()
            .map(
                q ->
                    (q.definition().period() == QuestPeriod.DAILY
                            && q.assignedDate().equals(yesterday)
                            && q.isActive())
                        ? q.withExpired()
                        : q)
            .collect(Collectors.toList());

    questCache.setQuests(uuid, updated);
    Thread.ofVirtual()
        .start(
            () ->
                updated.stream().filter(ActiveQuest::isExpired).forEach(q -> db.quests().save(q)));

    generateIfNeeded(uuid, today);
  }

  /** Полный сброс данных игрока (admin /dq reset). */
  public void resetPlayer(UUID uuid) {
    questCache.invalidate(uuid);
    Thread.ofVirtual().start(() -> db.quests().deleteAllForPlayer(uuid));
  }

  // ── Утилиты ───────────────────────────────────────────────────────────────

  private boolean isCurrentWeek(LocalDate date, LocalDate today) {
    LocalDate weekStart = today.with(DayOfWeek.MONDAY);
    LocalDate weekEnd = weekStart.plusDays(6);
    return !date.isBefore(weekStart) && !date.isAfter(weekEnd);
  }

  /** Активные (не expired) квесты игрока — для GUI и команд. */
  public List<ActiveQuest> getActiveQuests(UUID uuid) {
    return questCache
        .getQuests(uuid)
        .map(list -> list.stream().filter(q -> !q.isExpired()).toList())
        .orElse(List.of());
  }
}
