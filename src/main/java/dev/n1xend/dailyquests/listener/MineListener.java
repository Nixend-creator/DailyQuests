package dev.n1xend.dailyquests.listener;

import dev.n1xend.dailyquests.config.ConfigRoot;
import dev.n1xend.dailyquests.debug.DebugLogger;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestType;
import dev.n1xend.dailyquests.service.QuestService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

/**
 * Tracks block breaks for MINE quests. If natural-blocks-only=true, skips blocks that were
 * player-placed (tracked per-location in {@link PlaceListener#PLACED_BLOCKS}).
 *
 * <p>Previous implementation used chunk-level PDC which incorrectly marked ALL blocks in a chunk as
 * player-placed when any single block was placed.
 */
public final class MineListener implements Listener {

  private final QuestService qs;
  private final LanguageManager lang;
  private final DebugLogger debug;
  private final ConfigRoot cfg;

  public MineListener(QuestService qs, LanguageManager lang, DebugLogger debug, ConfigRoot cfg) {
    this.qs = qs;
    this.lang = lang;
    this.debug = debug;
    this.cfg = cfg;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onBreak(BlockBreakEvent e) {
    Player p = e.getPlayer();
    String mat = e.getBlock().getType().name();

    if (cfg.quests().naturalBlocksOnly()) {
      // Check exact block location — not chunk-level
      if (PlaceListener.PLACED_BLOCKS.remove(e.getBlock().getLocation())) {
        debug.trace("[Mine] Skipped player-placed: " + mat);
        return;
      }
    }

    debug.trace("[Mine] " + p.getName() + " mined " + mat);
    for (var r : qs.incrementProgress(p.getUniqueId(), QuestType.MINE, mat, 1)) {
      if (r.justCompleted()) {
        // Квест выполнен — авто-выдача награды + красивое уведомление
        var claimResult = qs.claimReward(p, r.quest().definition().id());
        var rewardForNotify =
            claimResult instanceof dev.n1xend.dailyquests.quest.QuestResult.Claimed claimed
                ? claimed.quest().definition().reward()
                : r.quest().definition().reward();
        qs.notifyQuestComplete(p, r.quest(), rewardForNotify);
        p.playSound(p.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
      } else {
        p.sendActionBar(
            lang.component(
                "quest.progress",
                "quest",
                qs.getQuestDisplayTitle(r.quest()),
                "progress",
                r.quest().progressDisplay()));
      }
    }
  }
}
