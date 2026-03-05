package dev.n1xend.dailyquests.listener;

import dev.n1xend.dailyquests.debug.DebugLogger;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestType;
import dev.n1xend.dailyquests.service.QuestService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

/** Tracks mob kills for KILL quests. [!] Only cache reads — no DB calls. */
public final class KillListener implements Listener {

  private final QuestService qs;
  private final LanguageManager lang;
  private final DebugLogger debug;

  public KillListener(QuestService qs, LanguageManager lang, DebugLogger debug) {
    this.qs = qs;
    this.lang = lang;
    this.debug = debug;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onDeath(EntityDeathEvent e) {
    Player p = e.getEntity().getKiller();
    if (p == null) return;
    String type = e.getEntity().getType().name();
    debug.trace("[Kill] " + p.getName() + " killed " + type);
    for (var r : qs.incrementProgress(p.getUniqueId(), QuestType.KILL, type, 1)) {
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
