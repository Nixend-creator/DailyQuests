package dev.n1xend.dailyquests.streak;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.config.ConfigRoot.*;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.player.PlayerStreakCache;
import dev.n1xend.dailyquests.service.RewardService;
import dev.n1xend.dailyquests.service.StreakService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StreakServiceTest {

  @Mock PlayerStreakCache streakCache;
  @Mock LanguageManager lang;
  @Mock RewardService rewardSvc;
  @Mock ComponentLogger logger;
  @Mock org.bukkit.entity.Player player;

  private StreakService service;
  private static final UUID UUID_1 = UUID.randomUUID();
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 3);

  @BeforeEach
  void setUp() {
    when(player.getUniqueId()).thenReturn(UUID_1);
    when(lang.component(anyString(), any(String[].class))).thenReturn(Component.empty());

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

    service = new StreakService(streakCache, lang, rewardSvc, logger, cfg);
    service.loadMilestones(
        List.of(
            new StreakMilestone(
                7,
                new dev.n1xend.dailyquests.quest.Reward(50, 0.0, List.of(), List.of()),
                "streak.milestone.7",
                7),
            new StreakMilestone(
                30,
                new dev.n1xend.dailyquests.quest.Reward(200, 0.0, List.of(), List.of()),
                "streak.milestone.30",
                0)));
  }

  @Test
  void getStreak_playerNotInCache_returnsFresh() {
    when(streakCache.get(UUID_1)).thenReturn(Optional.empty());
    StreakData streak = service.getStreak(UUID_1);
    assertEquals(0, streak.currentStreak());
  }

  @Test
  void getStreak_playerInCache_returnsData() {
    StreakData data = StreakData.fresh(UUID_1).applyLogin(TODAY, 1).updated();
    when(streakCache.get(UUID_1)).thenReturn(Optional.of(data));
    assertEquals(1, service.getStreak(UUID_1).currentStreak());
  }

  @Test
  void nextMilestone_belowFirst_returnsFirst() {
    StreakData fresh = StreakData.fresh(UUID_1);
    when(streakCache.get(UUID_1)).thenReturn(Optional.of(fresh));
    when(streakCache.isMilestoneClaimed(eq(UUID_1), anyInt())).thenReturn(false);
    StreakMilestone next = service.nextMilestone(UUID_1);
    assertNotNull(next);
    assertEquals(7, next.days());
  }

  @Test
  void nextMilestone_firstClaimed_returnsSecond() {
    // simulate 10-day streak (past both 7 and 30-day milestones check)
    StreakData s = new StreakData(UUID_1, 10, 10, TODAY, false);
    when(streakCache.get(UUID_1)).thenReturn(Optional.of(s));
    when(streakCache.isMilestoneClaimed(UUID_1, 7)).thenReturn(true);
    when(streakCache.isMilestoneClaimed(UUID_1, 30)).thenReturn(false);
    StreakMilestone next = service.nextMilestone(UUID_1);
    assertNotNull(next);
    assertEquals(30, next.days());
  }

  @Test
  void nextMilestone_allClaimed_returnsNull() {
    StreakData s = new StreakData(UUID_1, 35, 35, TODAY, false);
    when(streakCache.get(UUID_1)).thenReturn(Optional.of(s));
    when(streakCache.isMilestoneClaimed(UUID_1, 7)).thenReturn(true);
    when(streakCache.isMilestoneClaimed(UUID_1, 30)).thenReturn(true);
    assertNull(service.nextMilestone(UUID_1));
  }

  @Test
  void resetPlayer_invalidatesCache() {
    service.resetPlayer(UUID_1);
    verify(streakCache).invalidate(UUID_1);
  }
}
