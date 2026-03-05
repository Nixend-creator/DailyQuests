package dev.n1xend.dailyquests.listener;

import dev.n1xend.dailyquests.debug.DebugLogger;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestType;
import dev.n1xend.dailyquests.service.QuestService;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Tracks block placements for PLACE quests. Also maintains a shared in-memory set of player-placed
 * block locations so MineListener can skip them (natural-blocks-only mode).
 *
 * <p>Uses a bounded LRU cache (max 50 000 locations) to avoid memory leaks.
 */
public final class PlaceListener implements Listener {

  /** Shared placed-block registry — key = Location, value = dummy Boolean. */
  static final Set<Location> PLACED_BLOCKS =
      Collections.newSetFromMap(
          Collections.synchronizedMap(
              new LinkedHashMap<>() {
                private static final int MAX = 50_000;

                @Override
                protected boolean removeEldestEntry(Map.Entry<Location, Boolean> e) {
                  return size() > MAX;
                }
              }));

  private final QuestService qs;
  private final LanguageManager lang;
  private final DebugLogger debug;

  public PlaceListener(QuestService qs, LanguageManager lang, DebugLogger debug) {
    this.qs = qs;
    this.lang = lang;
    this.debug = debug;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onPlace(BlockPlaceEvent e) {
    Player p = e.getPlayer();
    String mat = e.getBlockPlaced().getType().name();

    // Register placed block so MineListener can skip it.
    // Skip creative-mode placements — player is just decorating, not cheating.
    if (p.getGameMode() != org.bukkit.GameMode.CREATIVE
        && p.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
      PLACED_BLOCKS.add(e.getBlockPlaced().getLocation());
    }

    debug.trace("[Place] " + p.getName() + " placed " + mat);
    for (var r : qs.incrementProgress(p.getUniqueId(), QuestType.PLACE, mat, 1)) {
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
