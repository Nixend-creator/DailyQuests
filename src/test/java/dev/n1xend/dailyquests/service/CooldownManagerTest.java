package dev.n1xend.dailyquests.service;

import static org.junit.jupiter.api.Assertions.*;

import dev.n1xend.dailyquests.util.CooldownManager;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CooldownManagerTest {

  private final CooldownManager cd = new CooldownManager(Duration.ofSeconds(5));
  private final UUID u = UUID.randomUUID();

  @Test
  void notOnCooldown_byDefault() {
    assertFalse(cd.isOnCooldown(u));
  }

  @Test
  void onCooldown_afterSet() {
    cd.set(u);
    assertTrue(cd.isOnCooldown(u));
  }

  @Test
  void clear_removesEntry() {
    cd.set(u);
    cd.clear(u);
    assertFalse(cd.isOnCooldown(u));
  }

  @Test
  void remaining_positive_afterSet() {
    cd.set(u);
    assertTrue(cd.remainingSeconds(u) > 0);
  }

  @Test
  void remaining_zero_ifNotSet() {
    assertEquals(0, cd.remainingSeconds(u));
  }

  @Test
  void different_uuids_independent() {
    UUID u2 = UUID.randomUUID();
    cd.set(u);
    assertFalse(cd.isOnCooldown(u2));
  }
}
