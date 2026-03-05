package dev.n1xend.dailyquests.listener;

import dev.n1xend.dailyquests.debug.DebugLogger;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestType;
import dev.n1xend.dailyquests.service.QuestService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Tracks walked blocks for WALK quests. Counts horizontal distance only (ignores Y to avoid
 * jump-farming). Does NOT count: riding, swimming, flying (creative/elytra).
 */
public final class WalkListener implements Listener {

  private static final double MIN_STEP = 0.05; // minimum horizontal move to count
  private final QuestService qs;
  private final LanguageManager lang;
  private final DebugLogger debug;
  private final Map<UUID, Double> acc = new HashMap<>();

  public WalkListener(QuestService qs, LanguageManager lang, DebugLogger debug) {
    this.qs = qs;
    this.lang = lang;
    this.debug = debug;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onMove(PlayerMoveEvent e) {
    Location from = e.getFrom();
    Location to = e.getTo();

    // Only count horizontal block changes
    if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;

    Player p = e.getPlayer();

    // Skip flying (creative/spectator), riding, gliding
    if (p.isFlying() || p.isGliding() || p.isInsideVehicle()) return;
    if (p.getGameMode() == org.bukkit.GameMode.CREATIVE
        || p.getGameMode() == org.bukkit.GameMode.SPECTATOR) return;

    // Horizontal distance only (no Y jump farming)
    double dx = to.getX() - from.getX();
    double dz = to.getZ() - from.getZ();
    double dist = Math.sqrt(dx * dx + dz * dz);
    if (dist < MIN_STEP) return;

    UUID uuid = p.getUniqueId();
    double total = acc.merge(uuid, dist, Double::sum);
    int whole = (int) total;
    if (whole >= 1) {
      acc.put(uuid, total - whole);
      debug.verbose(
          "[Walk] " + p.getName() + " walked " + whole + " blocks (acc=" + (total - whole) + ")");
      for (var r : qs.incrementProgress(uuid, QuestType.WALK, "ANY", whole)) {
        if (r.justCompleted()) {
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

  @EventHandler
  public void onQuit(PlayerQuitEvent e) {
    acc.remove(e.getPlayer().getUniqueId());
  }
}
