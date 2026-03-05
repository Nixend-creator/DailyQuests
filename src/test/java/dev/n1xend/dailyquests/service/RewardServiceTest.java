package dev.n1xend.dailyquests.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import dev.n1xend.dailyquests.quest.Reward;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link RewardService}. Bukkit calls are mocked — no server required.
 *
 * @author n1xend
 */
@ExtendWith(MockitoExtension.class)
class RewardServiceTest {

  @Mock Player player;
  @Mock Logger logger;

  RewardService service;

  @BeforeEach
  void setUp() {
    service = new RewardService(Logger.getLogger("test"));
    // Vault NOT hooked — money rewards silently skipped
  }

  @Test
  void give_nullReward_doesNothing() {
    assertDoesNotThrow(() -> service.give(player, null));
    verifyNoInteractions(player);
  }

  @Test
  void give_emptyReward_doesNothing() {
    assertDoesNotThrow(() -> service.give(player, Reward.EMPTY));
    verifyNoInteractions(player);
  }

  @Test
  void give_expReward_callsGiveExp() {
    Reward reward = new Reward(500, 0.0, List.of(), List.of());
    service.give(player, reward);
    verify(player).giveExp(500);
  }

  @Test
  void give_moneyReward_noVault_skippedSilently() {
    Reward reward = new Reward(0, 100.0, List.of(), List.of());
    // Should not throw even without Vault hooked
    assertDoesNotThrow(() -> service.give(player, reward));
  }

  @Test
  void isVaultAvailable_beforeHook_returnsFalse() {
    assertFalse(service.isVaultAvailable());
  }
}
