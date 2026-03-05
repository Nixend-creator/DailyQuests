package dev.n1xend.dailyquests.event;

import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.quest.Reward;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a player claims the reward for a completed quest (before reward delivery).
 *
 * <p>Cancelling prevents reward delivery and keeps the quest in COMPLETED state.
 *
 * @author n1xend
 */
public final class QuestClaimedEvent extends Event implements Cancellable {

  private static final HandlerList HANDLERS = new HandlerList();

  private final Player player;
  private final ActiveQuest quest;
  private Reward reward; // mutable — listeners can modify the reward
  private boolean cancelled;

  public QuestClaimedEvent(Player player, ActiveQuest quest, Reward reward) {
    this.player = player;
    this.quest = quest;
    this.reward = reward;
  }

  /** The player claiming the reward. */
  public Player getPlayer() {
    return player;
  }

  /** The quest being claimed. */
  public ActiveQuest getQuest() {
    return quest;
  }

  /**
   * The reward that will be delivered. Listeners may call {@link #setReward(Reward)} to override
   * it.
   */
  public Reward getReward() {
    return reward;
  }

  /** Override the reward to be delivered. Pass {@link Reward#EMPTY} to suppress delivery. */
  public void setReward(Reward reward) {
    this.reward = reward;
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
