package dev.n1xend.dailyquests.util;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Профилировщик времени старта плагина (стандарт §32).
 *
 * <p>Логирует время каждого этапа onEnable. Этапы дольше 200ms помечаются как SLOW.
 *
 * <pre>
 * [Startup] ──────────────────────────
 * [Startup] Config     :  12ms
 * [Startup] Database   : 234ms  ← SLOW (>200ms)
 * [Startup] TOTAL      : 361ms
 * </pre>
 */
public final class StartupTimer {

  private static final long SLOW_THRESHOLD_MS = 200;
  private static final int COL_WIDTH = 14;

  private final Logger logger;
  private final long pluginStart;
  private final List<StageResult> results = new ArrayList<>();

  private long stageStart;

  public StartupTimer(Logger logger) {
    this.logger = logger;
    this.pluginStart = System.currentTimeMillis();
  }

  public void stage(String name) {
    stageStart = System.currentTimeMillis();
  }

  public void end(String name) {
    long elapsed = System.currentTimeMillis() - stageStart;
    results.add(new StageResult(name, elapsed));
  }

  public void printSummary() {
    long total = System.currentTimeMillis() - pluginStart;
    logger.info("[Startup] " + "─".repeat(36));
    for (StageResult r : results) {
      String slow = r.ms() > SLOW_THRESHOLD_MS ? "  ← SLOW (>" + SLOW_THRESHOLD_MS + "ms)" : "";
      logger.info(("[Startup] %-" + COL_WIDTH + "s: %3dms%s").formatted(r.stage(), r.ms(), slow));
    }
    logger.info("[Startup] " + "─".repeat(36));
    String totalSlow = total > 1000 ? "  ← WARN: slow startup!" : "";
    logger.info(("[Startup] %-" + COL_WIDTH + "s: %3dms%s").formatted("TOTAL", total, totalSlow));
  }

  private record StageResult(String stage, long ms) {}
}
