package dev.n1xend.dailyquests.event;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.quest.QuestDefinition;
import dev.n1xend.dailyquests.quest.QuestDifficulty;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import dev.n1xend.dailyquests.quest.QuestType;
import dev.n1xend.dailyquests.quest.Reward;
import dev.n1xend.dailyquests.streak.StreakData;
import dev.n1xend.dailyquests.streak.StreakData.LoginOutcome;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Tests that custom events carry correct data and support cancellation.
 *
 * @author n1xend
 */
@ExtendWith(MockitoExtension.class)
class EventsTest {

  @Mock Player player;

  private static final QuestDefinition DEF =
      new QuestDefinition(
          "kill_zombie",
          QuestType.KILL,
          QuestPeriod.DAILY,
          "ZOMBIE",
          50,
          QuestDifficulty.EASY,
          Reward.EMPTY);

  @Test
  void questCompletedEvent_notCancelledByDefault() {
    ActiveQuest q = ActiveQuest.create(UUID.randomUUID(), DEF, LocalDate.now());
    var event = new QuestCompletedEvent(player, q);
    assertFalse(event.isCancelled());
    assertSame(player, event.getPlayer());
    assertSame(q, event.getQuest());
  }

  @Test
  void questCompletedEvent_canBeCancelled() {
    var event =
        new QuestCompletedEvent(
            player, ActiveQuest.create(UUID.randomUUID(), DEF, LocalDate.now()));
    event.setCancelled(true);
    assertTrue(event.isCancelled());
  }

  @Test
  void questClaimedEvent_rewardCanBeModified() {
    ActiveQuest q =
        ActiveQuest.create(UUID.randomUUID(), DEF, LocalDate.now())
            .withProgressAdded(50)
            .withClaimed();
    Reward original = new Reward(100, 0, List.of(), List.of());
    Reward modified = new Reward(200, 0, List.of(), List.of());

    var event = new QuestClaimedEvent(player, q, original);
    assertEquals(original, event.getReward());

    event.setReward(modified);
    assertEquals(modified, event.getReward());
  }

  @Test
  void streakUpdatedEvent_brokenOutcome_carriesOldStreak() {
    UUID uuid = UUID.randomUUID();
    StreakData prev = new StreakData(uuid, 7, 10, LocalDate.now().minusDays(5), false);
    StreakData next = new StreakData(uuid, 1, 10, LocalDate.now(), false);

    var event = new StreakUpdatedEvent(player, prev, next, LoginOutcome.BROKEN, 7);

    assertEquals(LoginOutcome.BROKEN, event.getOutcome());
    assertEquals(7, event.getBrokenStreak());
    assertEquals(prev, event.getPreviousStreak());
    assertEquals(next, event.getNewStreak());
  }

  @Test
  void streakUpdatedEvent_duplicateOutcome_brokenStreakIsZero() {
    UUID uuid = UUID.randomUUID();
    StreakData data = new StreakData(uuid, 5, 5, LocalDate.now(), false);
    var event = new StreakUpdatedEvent(player, data, data, LoginOutcome.DUPLICATE, 0);
    assertEquals(0, event.getBrokenStreak());
  }
}
