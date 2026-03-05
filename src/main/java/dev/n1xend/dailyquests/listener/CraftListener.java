package dev.n1xend.dailyquests.listener;

import dev.n1xend.dailyquests.debug.DebugLogger;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestType;
import dev.n1xend.dailyquests.service.QuestService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;

/** Tracks crafting for CRAFT quests. Shift-click: delta = stacks * result.amount. */
public final class CraftListener implements Listener {

  private final QuestService qs;
  private final LanguageManager lang;
  private final DebugLogger debug;

  public CraftListener(QuestService qs, LanguageManager lang, DebugLogger debug) {
    this.qs = qs;
    this.lang = lang;
    this.debug = debug;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onCraft(CraftItemEvent e) {
    if (!(e.getWhoClicked() instanceof Player p)) return;
    var result = e.getRecipe().getResult();
    String mat = result.getType().name();
    int delta = e.isShiftClick() ? calcShift(e) * result.getAmount() : result.getAmount();
    debug.trace("[Craft] " + p.getName() + " crafted " + delta + "x " + mat);
    for (var r : qs.incrementProgress(p.getUniqueId(), QuestType.CRAFT, mat, delta)) {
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

  private int calcShift(CraftItemEvent e) {
    // CraftItemEvent.getInventory() is @NotNull in Paper 1.21 — no null check needed
    int min = Integer.MAX_VALUE;
    for (var item : e.getInventory().getMatrix()) {
      if (item != null && !item.getType().isAir()) min = Math.min(min, item.getAmount());
    }
    return min == Integer.MAX_VALUE ? 1 : min;
  }
}
