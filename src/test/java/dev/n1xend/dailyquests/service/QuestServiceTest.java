package dev.n1xend.dailyquests.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.config.ConfigRoot.*;
import dev.n1xend.dailyquests.database.DatabaseManager;
import dev.n1xend.dailyquests.database.repository.QuestRepository;
import dev.n1xend.dailyquests.player.PlayerQuestCache;
import dev.n1xend.dailyquests.quest.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** Unit-tests for QuestService - pure Mockito, no Bukkit. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class QuestServiceTest {

  @Mock PlayerQuestCache questCache;
  @Mock DatabaseManager db;
  @Mock QuestRepository questRepo;
  @Mock RewardService rewardSvc;
  @Mock ComponentLogger logger;

  private QuestService service;
  private static final UUID UUID_1 = UUID.randomUUID();
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 3);

  private QuestDefinition killDef, mineDef, weeklyKillDef;

  @BeforeEach
  void setUp() {
    when(db.quests()).thenReturn(questRepo);

    ConfigRoot cfg =
        new ConfigRoot(
            "en",
            1,
            new QuestsConfig(3, 2, true),
            new StreakConfig(1, 30),
            new DatabaseConfig(
                "sqlite",
                "localhost",
                3306,
                "dq",
                "root",
                "",
                1,
                30000L,
                600000L,
                1800000L,
                60000L),
            new RewardsConfig(false),
            new DebugConfig(false, "BASIC"));

    service = new QuestService(questCache, db, rewardSvc, logger, cfg);

    killDef =
        new QuestDefinition(
            "kill_zombie_50",
            QuestType.KILL,
            QuestPeriod.DAILY,
            "ZOMBIE",
            50,
            QuestDifficulty.EASY,
            Reward.EMPTY);
    mineDef =
        new QuestDefinition(
            "mine_iron_32",
            QuestType.MINE,
            QuestPeriod.DAILY,
            "IRON_ORE",
            32,
            QuestDifficulty.MEDIUM,
            Reward.EMPTY);
    weeklyKillDef =
        new QuestDefinition(
            "kill_zomb_weekly",
            QuestType.KILL,
            QuestPeriod.WEEKLY,
            "ZOMBIE",
            100,
            QuestDifficulty.MEDIUM,
            Reward.EMPTY);

    service.loadDefinitions(
        Map.of(
            killDef.id(), killDef,
            mineDef.id(), mineDef,
            weeklyKillDef.id(), weeklyKillDef));
  }

  // ── incrementProgress ─────────────────────────────────────────────────────

  @Test
  void increment_matchingType_updatesProgress() {
    ActiveQuest q = ActiveQuest.create(UUID_1, killDef, TODAY);
    when(questCache.getQuests(UUID_1)).thenReturn(Optional.of(List.of(q)));

    var results = service.incrementProgress(UUID_1, QuestType.KILL, "ZOMBIE", 10);

    assertEquals(1, results.size());
    assertEquals(10, results.get(0).quest().progress());
    assertFalse(results.get(0).justCompleted());
    verify(questCache).updateQuest(argThat(u -> u.progress() == 10));
  }

  @Test
  void increment_wrongType_ignored() {
    when(questCache.getQuests(UUID_1))
        .thenReturn(Optional.of(List.of(ActiveQuest.create(UUID_1, killDef, TODAY))));
    assertTrue(service.incrementProgress(UUID_1, QuestType.MINE, "IRON_ORE", 5).isEmpty());
    verify(questCache, never()).updateQuest(any());
  }

  @Test
  void increment_wrongTarget_ignored() {
    when(questCache.getQuests(UUID_1))
        .thenReturn(Optional.of(List.of(ActiveQuest.create(UUID_1, killDef, TODAY))));
    assertTrue(service.incrementProgress(UUID_1, QuestType.KILL, "SKELETON", 1).isEmpty());
  }

  @Test
  void increment_reachesTarget_setsCompleted() {
    ActiveQuest almost = ActiveQuest.create(UUID_1, killDef, TODAY).withProgressAdded(49);
    when(questCache.getQuests(UUID_1)).thenReturn(Optional.of(List.of(almost)));

    var results = service.incrementProgress(UUID_1, QuestType.KILL, "ZOMBIE", 1);

    assertEquals(1, results.size());
    assertTrue(results.get(0).justCompleted());
    assertEquals(QuestStatus.COMPLETED, results.get(0).quest().status());
  }

  @Test
  void increment_alreadyCompleted_skipped() {
    ActiveQuest done = ActiveQuest.create(UUID_1, killDef, TODAY).withProgressAdded(50);
    when(questCache.getQuests(UUID_1)).thenReturn(Optional.of(List.of(done)));
    assertTrue(service.incrementProgress(UUID_1, QuestType.KILL, "ZOMBIE", 1).isEmpty());
  }

  @Test
  void increment_notInCache_returnsEmpty() {
    when(questCache.getQuests(UUID_1)).thenReturn(Optional.empty());
    assertTrue(service.incrementProgress(UUID_1, QuestType.KILL, "ZOMBIE", 1).isEmpty());
  }

  @Test
  void increment_dailyAndWeeklyBothMatch_bothUpdated() {
    when(questCache.getQuests(UUID_1))
        .thenReturn(
            Optional.of(
                List.of(
                    ActiveQuest.create(UUID_1, killDef, TODAY),
                    ActiveQuest.create(UUID_1, weeklyKillDef, TODAY))));
    assertEquals(2, service.incrementProgress(UUID_1, QuestType.KILL, "ZOMBIE", 1).size());
  }

  @Test
  void increment_anyTarget_matchesAll() {
    QuestDefinition anyKill =
        new QuestDefinition(
            "kill_any",
            QuestType.KILL,
            QuestPeriod.DAILY,
            "ANY",
            5,
            QuestDifficulty.EASY,
            Reward.EMPTY);
    service.loadDefinitions(Map.of(anyKill.id(), anyKill));
    when(questCache.getQuests(UUID_1))
        .thenReturn(Optional.of(List.of(ActiveQuest.create(UUID_1, anyKill, TODAY))));
    assertFalse(service.incrementProgress(UUID_1, QuestType.KILL, "CREEPER", 1).isEmpty());
  }

  // ── getActiveQuests ───────────────────────────────────────────────────────

  @Test
  void getActiveQuests_excludesExpired() {
    when(questCache.getQuests(UUID_1))
        .thenReturn(
            Optional.of(
                List.of(
                    ActiveQuest.create(UUID_1, killDef, TODAY),
                    ActiveQuest.create(UUID_1, mineDef, TODAY).withExpired())));
    var result = service.getActiveQuests(UUID_1);
    assertEquals(1, result.size());
    assertEquals(killDef.id(), result.get(0).definition().id());
  }

  @Test
  void getActiveQuests_notLoaded_returnsEmpty() {
    when(questCache.getQuests(UUID_1)).thenReturn(Optional.empty());
    assertTrue(service.getActiveQuests(UUID_1).isEmpty());
  }

  // ── resetPlayer ───────────────────────────────────────────────────────────

  @Test
  void resetPlayer_invalidatesCache() {
    service.resetPlayer(UUID_1);
    verify(questCache).invalidate(UUID_1);
  }
}
