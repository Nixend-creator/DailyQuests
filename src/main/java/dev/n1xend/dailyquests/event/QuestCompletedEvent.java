package dev.n1xend.dailyquests.event;

import dev.n1xend.dailyquests.quest.ActiveQuest;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a player reaches 100% progress on a quest (before reward claim).
 *
 * <p>Cancelling this event prevents the quest from being marked as COMPLETED and suppresses the
 * completion message. Useful for conditional quest systems.
 *
 * @author n1xend
 */
public final class QuestCompletedEvent extends Event implements Cancellable {

  private static final HandlerList HANDLERS = new HandlerList();

  private final Player player;
  private final ActiveQuest quest;
  private boolean cancelled;

  public QuestCompletedEvent(Player player, ActiveQuest quest) {
    this.player = player;
    this.quest = quest;
  }

  /** The player who completed the quest. */
  public Player getPlayer() {
    return player;
  }

  /** The quest that was completed. */
  public ActiveQuest getQuest() {
    return quest;
  }

  @Override
  public boolean isCancelled() {
    return cancelled;
  }

  @Override
  public void setCancelled(boolean c) {
    this.cancelled = c;
  }

  @Override
  public @NotNull HandlerList getHandlers() {
    return HANDLERS;
  }

  public static HandlerList getHandlerList() {
    return HANDLERS;
  }
}
