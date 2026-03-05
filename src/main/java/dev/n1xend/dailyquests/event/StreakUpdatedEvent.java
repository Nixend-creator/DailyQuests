package dev.n1xend.dailyquests.event;

import dev.n1xend.dailyquests.streak.StreakData;
import dev.n1xend.dailyquests.streak.StreakData.LoginOutcome;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired after a player's streak is updated on login.
 *
 * <p>This event is informational — it cannot be cancelled. Use {@link LoginOutcome} to determine
 * what happened:
 *
 * <ul>
 *   <li>{@link LoginOutcome#CONTINUED} — streak incremented normally
 *   <li>{@link LoginOutcome#BROKEN} — streak reset; {@link #getBrokenStreak()} > 0
 *   <li>{@link LoginOutcome#GRACE_USED} — grace period consumed, streak saved
 *   <li>{@link LoginOutcome#DUPLICATE} — player already logged in today, no change
 * </ul>
 *
 * @author n1xend
 */
public final class StreakUpdatedEvent extends Event {

  private static final HandlerList HANDLERS = new HandlerList();

  private final Player player;
  private final StreakData previousStreak;
  private final StreakData newStreak;
  private final LoginOutcome outcome;
  private final int brokenStreak;

  public StreakUpdatedEvent(
      Player player,
      StreakData previousStreak,
      StreakData newStreak,
      LoginOutcome outcome,
      int brokenStreak) {
    this.player = player;
    this.previousStreak = previousStreak;
    this.newStreak = newStreak;
    this.outcome = outcome;
    this.brokenStreak = brokenStreak;
  }

  /** The player whose streak was updated. */
  public Player getPlayer() {
    return player;
  }

  /** Streak state before this login. */
  public StreakData getPreviousStreak() {
    return previousStreak;
  }

  /** Streak state after this login. */
  public StreakData getNewStreak() {
    return newStreak;
  }

  /** What happened to the streak. */
  public LoginOutcome getOutcome() {
    return outcome;
  }

  /**
   * The length of the streak that was broken. Only meaningful when {@link #getOutcome()} == {@link
   * LoginOutcome#BROKEN}. Returns 0 otherwise.
   */
  public int getBrokenStreak() {
    return brokenStreak;
  }

  @Override
  public @NotNull HandlerList getHandlers() {
    return HANDLERS;
  }

  public static HandlerList getHandlerList() {
    return HANDLERS;
  }
}
