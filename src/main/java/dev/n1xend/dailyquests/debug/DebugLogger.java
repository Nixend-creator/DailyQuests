package dev.n1xend.dailyquests.debug;

import java.util.logging.Logger;

/** Conditional logger BASIC/VERBOSE/TRACE. enabled=false => zero overhead. */
public final class DebugLogger {
  public enum Level {
    BASIC,
    VERBOSE,
    TRACE
  }

  private volatile boolean enabled;
  private volatile Level level;
  private final Logger logger;

  public DebugLogger(Logger logger, boolean enabled, String levelStr) {
    this.logger = logger;
    this.enabled = enabled;
    this.level = parseLevel(levelStr);
  }

  public void basic(String m) {
    if (enabled) logger.info("[DQ/BASIC] " + m);
  }

  public void verbose(String m) {
    if (enabled && level.ordinal() >= Level.VERBOSE.ordinal()) logger.info("[DQ/VERBOSE] " + m);
  }

  public void trace(String m) {
    if (enabled && level.ordinal() >= Level.TRACE.ordinal()) logger.fine("[DQ/TRACE] " + m);
  }

  public void toggle() {
    enabled = !enabled;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void update(boolean e, String l) {
    this.enabled = e;
    this.level = parseLevel(l);
  }

  private static Level parseLevel(String s) {
    try {
      return Level.valueOf(s.toUpperCase(java.util.Locale.ROOT));
    } catch (Exception e) {
      return Level.BASIC;
    }
  }
}
