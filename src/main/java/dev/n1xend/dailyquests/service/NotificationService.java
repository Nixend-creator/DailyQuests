package dev.n1xend.dailyquests.service;

import dev.n1xend.dailyquests.event.QuestCompletedEvent;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.QuestResult;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Centralised notification logic so listeners stay thin. All player-facing messages go through
 * LanguageManager (no hardcoded strings).
 */
public final class NotificationService {

  private final LanguageManager lang;

  public NotificationService(LanguageManager lang) {
    this.lang = lang;
  }

  /** Called after incrementProgress returns a Progress result. */
  public void onProgress(Player player, QuestResult.Progress result) {
    if (result.justCompleted()) {
      // Fire cancellable event — other plugins can react or suppress the notification
      QuestCompletedEvent ev = new QuestCompletedEvent(player, result.quest());
      Bukkit.getPluginManager().callEvent(ev);
      if (!ev.isCancelled()) {
        // completed state is handled via notifyQuestComplete in listeners
        player.playSound(
            player.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
      }
    } else {
      // ActionBar handled in individual listeners via QuestService.getQuestDisplayTitle()
    }
  }

  /** Called after claimReward. */
  public void onClaim(Player player, QuestResult result) {
    switch (result) {
      case QuestResult.Claimed c -> {
        String title =
            dev.n1xend.dailyquests.util.RuTranslations.target(c.quest().definition().targetRaw());
        lang.send(player, "quest.claimed", "quest", title);
      }
      case QuestResult.AlreadyClaimed a -> lang.send(player, "quest.already-claimed");
      case QuestResult.NotCompleted n -> lang.send(player, "quest.not-completed");
      case QuestResult.NotFound nf -> lang.send(player, "quest.not-found");
      default -> lang.send(player, "error.internal");
    }
  }
}
