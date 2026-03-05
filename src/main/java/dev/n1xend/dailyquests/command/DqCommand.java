package dev.n1xend.dailyquests.command;

import dev.n1xend.dailyquests.gui.QuestGui;
import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.module.ModuleManager;
import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.service.NotificationService;
import dev.n1xend.dailyquests.service.QuestService;
import dev.n1xend.dailyquests.service.StreakService;
import dev.n1xend.dailyquests.streak.StreakData;
import dev.n1xend.dailyquests.streak.StreakMilestone;
import dev.n1xend.dailyquests.util.CooldownManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.incendo.cloud.bukkit.parser.PlayerParser;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;

/**
 * /dq command tree (Cloud 2.0.0-beta.10 + Paper).
 *
 * <pre>
 *   /dq               — open quest GUI         [dq.use]
 *   /dq claim [id]    — claim quest(s)         [dq.use]
 *   /dq streak        — streak info            [dq.use]
 *   /dq reload        — hot reload config      [dq.admin]
 *   /dq reset <target> — admin: reset player   [dq.admin]
 * </pre>
 */
public final class DqCommand {

  private final LegacyPaperCommandManager<CommandSender> cm;
  private final QuestService qs;
  private final StreakService ss;
  private final LanguageManager lang;
  private final NotificationService notify;
  private final CooldownManager cd;
  private final ModuleManager modules;
  private final Plugin plugin;

  public DqCommand(
      LegacyPaperCommandManager<CommandSender> cm,
      QuestService qs,
      StreakService ss,
      LanguageManager lang,
      NotificationService notify,
      CooldownManager cd,
      ModuleManager modules,
      Plugin plugin) {
    this.cm = cm;
    this.qs = qs;
    this.ss = ss;
    this.lang = lang;
    this.notify = notify;
    this.cd = cd;
    this.modules = modules;
    this.plugin = plugin;
  }

  public void register() {
    registerRoot();
    registerClaim();
    registerStreak();
    registerReload();
    registerReset();
  }

  // ── /dq ──────────────────────────────────────────────────────────────────

  private void registerRoot() {
    cm.command(
        cm.commandBuilder("dq")
            .permission("dq.use")
            .handler(
                ctx -> {
                  if (!(ctx.sender() instanceof Player p)) {
                    lang.send(ctx.sender(), "general.player-only");
                    return;
                  }
                  // GUI must be opened on the main thread (Bukkit inventory API requirement)
                  plugin
                      .getServer()
                      .getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            StreakData streak = ss.getStreak(p.getUniqueId());
                            new QuestGui(p, qs, lang, streak, plugin).open(p);
                          });
                }));
  }

  // ── /dq claim [quest-id] ─────────────────────────────────────────────────

  private void registerClaim() {
    // SuggestionProvider<C> must return CompletableFuture<Iterable<Suggestion>>
    SuggestionProvider<CommandSender> completedQuestIds =
        (ctx, input) -> {
          if (!(ctx.sender() instanceof Player p)) {
            return CompletableFuture.completedFuture(List.of());
          }
          List<Suggestion> suggestions =
              qs.getActiveQuests(p.getUniqueId()).stream()
                  .filter(ActiveQuest::isCompleted)
                  .map(q -> Suggestion.suggestion(q.definition().id()))
                  .toList();
          return CompletableFuture.completedFuture(suggestions);
        };

    cm.command(
        cm.commandBuilder("dq")
            .literal("claim")
            .permission("dq.use")
            .optional("quest-id", StringParser.stringParser(), completedQuestIds)
            .handler(
                ctx -> {
                  if (!(ctx.sender() instanceof Player p)) {
                    lang.send(ctx.sender(), "general.player-only");
                    return;
                  }
                  UUID uuid = p.getUniqueId();
                  if (cd.isOnCooldown(uuid)) {
                    lang.send(
                        p,
                        "command.cooldown",
                        "seconds",
                        String.valueOf(cd.remainingSeconds(uuid)));
                    return;
                  }
                  cd.set(uuid);
                  // Bukkit reward API requires main thread
                  plugin
                      .getServer()
                      .getScheduler()
                      .runTask(
                          plugin,
                          () -> {
                            String id = ctx.<String>optional("quest-id").orElse(null);
                            if (id != null) {
                              notify.onClaim(p, qs.claimReward(p, id));
                            } else {
                              qs.getActiveQuests(uuid).stream()
                                  .filter(ActiveQuest::isCompleted)
                                  .forEach(
                                      q ->
                                          notify.onClaim(
                                              p, qs.claimReward(p, q.definition().id())));
                            }
                          });
                }));
  }

  // ── /dq streak ───────────────────────────────────────────────────────────

  private void registerStreak() {
    cm.command(
        cm.commandBuilder("dq")
            .literal("streak")
            .permission("dq.use")
            .handler(
                ctx -> {
                  if (!(ctx.sender() instanceof Player p)) {
                    lang.send(ctx.sender(), "general.player-only");
                    return;
                  }
                  StreakData streak = ss.getStreak(p.getUniqueId());
                  lang.send(p, "streak.current", "streak", String.valueOf(streak.currentStreak()));
                  lang.send(p, "streak.longest", "longest", String.valueOf(streak.longestStreak()));
                  StreakMilestone next = ss.nextMilestone(p.getUniqueId());
                  if (next != null) {
                    lang.send(
                        p,
                        "streak.next-milestone",
                        "days",
                        String.valueOf(next.days()),
                        "remaining",
                        String.valueOf(next.days() - streak.currentStreak()));
                  } else {
                    lang.send(p, "streak.no-milestone");
                  }
                }));
  }

  // ── /dq reload ───────────────────────────────────────────────────────────

  private void registerReload() {
    cm.command(
        cm.commandBuilder("dq")
            .literal("reload")
            .permission("dq.admin")
            .handler(
                ctx -> {
                  ModuleManager.ReloadResult r = modules.reload();
                  if (r.success()) {
                    lang.send(ctx.sender(), "general.reload-success", "ms", String.valueOf(r.ms()));
                  } else {
                    lang.send(ctx.sender(), "general.reload-failed", "error", r.error());
                  }
                }));
  }

  // ── /dq reset <target> ───────────────────────────────────────────────────

  private void registerReset() {
    cm.command(
        cm.commandBuilder("dq")
            .literal("reset")
            .permission("dq.admin")
            // cloud-bukkit PlayerParser — правильный пакет для beta.10
            .required("target", PlayerParser.playerParser())
            .handler(
                ctx -> {
                  Player target = ctx.get("target");
                  qs.resetPlayer(target.getUniqueId());
                  ss.resetPlayer(target.getUniqueId());
                  lang.send(ctx.sender(), "quest.admin-reset", "player", target.getName());
                }));
  }
}
