package dev.n1xend.dailyquests.util;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe cooldown tracker for commands. */
public final class CooldownManager {
  private final Map<UUID, Long> map = new ConcurrentHashMap<>();
  private final long ms;

  public CooldownManager(Duration d) {
    this.ms = d.toMillis();
  }

  public boolean isOnCooldown(UUID u) {
    Long t = map.get(u);
    return t != null && (System.currentTimeMillis() - t) < ms;
  }

  public long remainingSeconds(UUID u) {
    Long t = map.get(u);
    if (t == null) return 0;
    long r = ms - (System.currentTimeMillis() - t);
    return r > 0 ? (r / 1000) + 1 : 0;
  }

  public void set(UUID u) {
    map.put(u, System.currentTimeMillis());
  }

  public void clear(UUID u) {
    map.remove(u);
  }
}
