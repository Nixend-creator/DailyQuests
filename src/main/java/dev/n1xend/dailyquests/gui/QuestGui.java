package dev.n1xend.dailyquests.gui;

import dev.n1xend.dailyquests.i18n.LanguageManager;
import dev.n1xend.dailyquests.quest.ActiveQuest;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import dev.n1xend.dailyquests.quest.Reward;
import dev.n1xend.dailyquests.service.QuestService;
import dev.n1xend.dailyquests.streak.StreakData;
import dev.n1xend.dailyquests.util.RuTranslations;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * GUI квестов — 6 рядов.
 *
 * <p>Логика взаимодействия:
 *
 * <ul>
 *   <li>Квест берётся автоматически при входе — не нужно «принимать» вручную
 *   <li>ЛКМ по ACTIVE → показать подробный прогресс в ActionBar
 *   <li>ПКМ по ACTIVE → отменить квест (даётся новый)
 *   <li>ЛКМ по CLAIMED → показать что уже получена награда
 * </ul>
 *
 * COMPLETED — награда выдаётся автоматически при выполнении, статус сразу переходит в CLAIMED.
 * Никаких ручных «claim» — просто играй.
 */
public final class QuestGui extends AbstractGui {

  private static final MiniMessage MM = MiniMessage.miniMessage();

  // Слоты: строка 1 (9-17) — ежедневные, строка 4 (36-44) — еженедельные
  private static final int DAILY_HEADER = 4; // центр верхней строки
  private static final int[] DAILY_SLOTS = {10, 11, 12, 13, 14, 15, 16};
  private static final int WEEKLY_HEADER = 31; // центр строки еженедельных
  private static final int[] WEEKLY_SLOTS = {37, 38, 39, 40, 41, 42, 43};
  private static final int STREAK_SLOT = 49;
  private static final int CLOSE_SLOT = 53;

  private final Player player;
  private final QuestService qs;
  private final LanguageManager lang;
  private final StreakData streak;
  private final Plugin plugin;
  private BukkitTask clockTask = null;

  public QuestGui(
      Player player, QuestService qs, LanguageManager lang, StreakData streak, Plugin plugin) {
    super(
        MM.deserialize(
            "<!italic><bold><dark_gray>⚔ </dark_gray><gold>DailyQuests</gold><dark_gray> ⚔</dark_gray></bold>"),
        6);
    this.player = player;
    this.qs = qs;
    this.lang = lang;
    this.streak = streak;
    this.plugin = plugin;
  }

  @Override
  public void open(Player p) {
    super.open(p);
    clockTask =
        plugin
            .getServer()
            .getScheduler()
            .runTaskTimer(
                plugin,
                () -> {
                  if (p.getOpenInventory().getTopInventory().equals(inv)) {
                    refresh();
                  } else {
                    BukkitTask t = clockTask;
                    if (t != null) t.cancel();
                  }
                },
                20L,
                20L);
  }

  @Override
  protected void populate() {
    // Рамка из стекла
    GuiItem border =
        GuiItem.of(new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(" ").build());
    GuiItem sep = GuiItem.of(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build());
    fillBorder(border);
    fillRow(3, sep); // разделитель между daily и weekly

    // Заголовок ежедневных
    set(
        DAILY_HEADER,
        GuiItem.of(
            new ItemBuilder(Material.SUNFLOWER)
                .name("<yellow><bold>☀ Ежедневные квесты</bold>")
                .lore(
                    "<gray>Обновляются каждый день в полночь",
                    "<dark_gray>До сброса: <white>" + countdown(false))
                .build()));

    // Заголовок еженедельных
    set(
        WEEKLY_HEADER,
        GuiItem.of(
            new ItemBuilder(Material.NETHER_STAR)
                .name("<aqua><bold>✦ Еженедельные квесты</bold>")
                .lore(
                    "<gray>Обновляются каждый понедельник",
                    "<dark_gray>До сброса: <white>" + countdown(true))
                .build()));

    // Стрик
    set(STREAK_SLOT, streakItem());

    // Кнопка закрытия
    set(
        CLOSE_SLOT,
        GuiItem.of(
            new ItemBuilder(Material.BARRIER).name("<red>✖ Закрыть").build(),
            e -> e.getWhoClicked().closeInventory()));

    // Квесты
    List<ActiveQuest> all = qs.getActiveQuests(player.getUniqueId());
    placeQuests(
        all.stream().filter(q -> q.definition().period() == QuestPeriod.DAILY).toList(),
        DAILY_SLOTS);
    placeQuests(
        all.stream().filter(q -> q.definition().period() == QuestPeriod.WEEKLY).toList(),
        WEEKLY_SLOTS);

    fill(GuiItem.of(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build()));
  }

  private void placeQuests(List<ActiveQuest> list, int[] slots) {
    for (int i = 0; i < Math.min(list.size(), slots.length); i++) {
      set(slots[i], questItem(list.get(i)));
    }
  }

  // ── Quest item ────────────────────────────────────────────────────────────

  private GuiItem questItem(ActiveQuest q) {
    boolean isDaily = q.definition().period() == QuestPeriod.DAILY;

    // Цвет + иконка в зависимости от статуса
    TextColor titleColor =
        switch (q.status()) {
          case ACTIVE -> NamedTextColor.WHITE;
          case COMPLETED -> NamedTextColor.GREEN;
          case CLAIMED -> NamedTextColor.GRAY;
          case EXPIRED -> NamedTextColor.DARK_GRAY;
        };

    // Иконка квеста
    Material icon =
        switch (q.status()) {
          case COMPLETED -> isDaily ? Material.EMERALD : Material.DIAMOND;
          case CLAIMED -> Material.LIME_DYE;
          case EXPIRED -> Material.BARRIER;
          case ACTIVE ->
              switch (q.definition().type()) {
                case KILL -> Material.IRON_SWORD;
                case MINE -> Material.IRON_PICKAXE;
                case PLACE -> Material.BRICKS;
                case CRAFT -> Material.CRAFTING_TABLE;
                case WALK -> Material.LEATHER_BOOTS;
              };
        };

    // Заголовок
    Component title =
        Component.empty()
            .decoration(TextDecoration.ITALIC, false)
            .color(titleColor)
            .append(statusPrefix(q))
            .append(questTitle(q));

    // Lore
    List<Component> lore = new ArrayList<>();

    // Тип и период
    String periodLabel = isDaily ? "<yellow>Ежедневный" : "<aqua>Еженедельный";
    String diffColor =
        switch (q.definition().difficulty()) {
          case EASY -> "<green>";
          case MEDIUM -> "<yellow>";
          case HARD -> "<red>";
        };
    String diffLabel =
        diffColor
            + lang.raw(
                "quest.difficulty-" + q.definition().difficulty().name().toLowerCase(Locale.ROOT));

    lore.add(plain("<dark_gray>⬩ " + periodLabel + " <dark_gray>⬩ " + diffLabel));
    lore.add(Component.empty());

    // Прогресс
    lore.add(plain("<gray>Прогресс:"));
    lore.add(plain(progressBar(q.progressFraction(), 20) + " <white>" + q.progressDisplay()));
    lore.add(Component.empty());

    // Статус
    lore.add(plain(statusLine(q)));

    // Подсказки по взаимодействию
    if (q.isActive()) {
      lore.add(Component.empty());
      lore.add(plain("<dark_gray>▸ <gray>ЛКМ: <white>посмотреть прогресс"));
      lore.add(plain("<dark_gray>▸ <gray>ПКМ: <red>отменить квест"));
    }

    // Награда
    Reward reward = q.definition().reward();
    if (reward.hasExp() || reward.hasMoney() || reward.hasItems()) {
      lore.add(Component.empty());
      lore.add(plain("<gold>⬛ Награда:"));
      if (reward.hasExp()) lore.add(plain("<gray>  • <green>+" + reward.exp() + " <white>опыта"));
      if (reward.hasMoney())
        lore.add(plain("<gray>  • <gold>+$" + String.format("%.0f", reward.money())));
      for (var item : reward.items()) {
        lore.add(
            Component.empty()
                .decoration(TextDecoration.ITALIC, false)
                .append(plain("<gray>  • <aqua>" + item.amount() + "x "))
                .append(materialComponent(item.material().name()).color(NamedTextColor.AQUA)));
      }
    }

    // Дата назначения
    lore.add(Component.empty());
    lore.add(plain("<dark_gray>Назначен: " + q.assignedDate()));

    ItemBuilder b = new ItemBuilder(icon).name(title).loreComponents(lore);
    if (q.isCompleted() || q.isClaimed()) b.glint();

    return GuiItem.of(
        b.build(),
        e -> {
          if (!(e.getWhoClicked() instanceof Player p)) return;
          boolean rightClick =
              e.getClick() == ClickType.RIGHT || e.getClick() == ClickType.SHIFT_RIGHT;

          switch (q.status()) {
            case ACTIVE -> {
              if (rightClick) {
                // ПКМ = отменить квест → тут же даётся новый
                qs.abandonQuest(p.getUniqueId(), q.definition().id());
                lang.send(p, "quest.abandoned", "quest", questTitleString(q));
                refresh();
              } else {
                // ЛКМ = показать прогресс в ActionBar
                p.sendActionBar(
                    Component.empty()
                        .append(plain("<gray>📋 "))
                        .append(questTitle(q).color(NamedTextColor.WHITE))
                        .append(
                            plain(
                                "<gray> → <aqua>"
                                    + q.progressDisplay()
                                    + " <gray>("
                                    + (int) (q.progressFraction() * 100)
                                    + "%)")));
              }
            }
            case CLAIMED -> {
              // Награда уже получена автоматически
              lang.send(p, "quest.already-claimed");
            }
            default -> {}
          }
        });
  }

  // ── Streak ────────────────────────────────────────────────────────────────

  private GuiItem streakItem() {
    int s = streak != null ? streak.currentStreak() : 0;
    int l = streak != null ? streak.longestStreak() : 0;

    String fireColor =
        s >= 30 ? "<light_purple>" : s >= 14 ? "<aqua>" : s >= 7 ? "<gold>" : "<yellow>";
    String emoji = s >= 30 ? "👑" : s >= 14 ? "💎" : s >= 7 ? "🌟" : "⚡";

    List<Component> lore = new ArrayList<>();
    lore.add(plain("<gray>Ваша текущая серия входов"));
    lore.add(Component.empty());
    lore.add(plain("<gray>Текущая серия: " + fireColor + "<bold>" + s + " дней</bold>"));
    lore.add(plain("<gray>Рекорд:        <white>" + l + " дней"));
    lore.add(Component.empty());
    if (s >= 7) lore.add(plain("<green>✔ Отличная работа! Продолжай!"));
    else if (s > 0) lore.add(plain("<yellow>Заходи каждый день для бонусов!"));
    else lore.add(plain("<gray>Начни серию сегодня!"));

    return GuiItem.of(
        new ItemBuilder(Material.BLAZE_ROD)
            .name(fireColor + emoji + " Серия входов: <bold>" + s + "</bold> дней")
            .loreComponents(lore)
            .build());
  }

  // ── Helpers ───────────────────────────────────────────────────────────────

  /** Иконка-префикс перед заголовком квеста */
  private Component statusPrefix(ActiveQuest q) {
    return plain(
        switch (q.status()) {
          case ACTIVE -> "<yellow>▶ ";
          case COMPLETED -> "<green>✔ ";
          case CLAIMED -> "<gray>✓ ";
          case EXPIRED -> "<dark_gray>✗ ";
        });
  }

  private Component questTitle(ActiveQuest q) {
    String prefix =
        switch (q.definition().type()) {
          case KILL -> "Убить " + q.definition().amount() + "x ";
          case MINE -> "Добыть " + q.definition().amount() + "x ";
          case PLACE -> "Поставить " + q.definition().amount() + "x ";
          case CRAFT -> "Скрафтить " + q.definition().amount() + "x ";
          case WALK -> "Пройти " + q.definition().amount() + " блоков";
        };

    Component base = Component.text(prefix).decoration(TextDecoration.ITALIC, false);
    if (q.definition().type().name().equals("WALK")) return base;
    return base.append(materialComponent(q.definition().targetRaw()));
  }

  /** Версия questTitle как строка для lang-сообщений */
  private String questTitleString(ActiveQuest q) {
    String targetName = RuTranslations.target(q.definition().targetRaw());
    return switch (q.definition().type()) {
      case KILL -> "Убить " + q.definition().amount() + "x " + targetName;
      case MINE -> "Добыть " + q.definition().amount() + "x " + targetName;
      case PLACE -> "Поставить " + q.definition().amount() + "x " + targetName;
      case CRAFT -> "Скрафтить " + q.definition().amount() + "x " + targetName;
      case WALK -> "Пройти " + q.definition().amount() + " блоков";
    };
  }

  /**
   * TranslatableComponent — клиент рендерит название на своём языке. Material →
   * "block.minecraft.sand" → «Песок» / «Sand» / «Sable» EntityType → "entity.minecraft.zombie" →
   * «Зомби» / «Zombie»
   */
  private Component materialComponent(String raw) {
    if (raw == null || raw.isEmpty()) return Component.empty();
    if ("ANY".equalsIgnoreCase(raw))
      return Component.text("любых")
          .decoration(TextDecoration.ITALIC, false)
          .color(NamedTextColor.GRAY);

    Material mat = Material.matchMaterial(raw);
    if (mat != null)
      return Component.translatable(mat.translationKey())
          .style(Style.empty().decoration(TextDecoration.ITALIC, false));

    try {
      EntityType entity = EntityType.valueOf(raw.toUpperCase(Locale.ROOT));
      return Component.translatable(entity.translationKey())
          .style(Style.empty().decoration(TextDecoration.ITALIC, false));
    } catch (IllegalArgumentException ignored) {
    }

    return Component.text(toTitleCase(raw)).decoration(TextDecoration.ITALIC, false);
  }

  private String statusLine(ActiveQuest q) {
    return switch (q.status()) {
      case ACTIVE -> "<yellow>⏳ В процессе...";
      case COMPLETED -> "<green><bold>✔ Выполнен! Награда получена автоматически.</bold>";
      case CLAIMED -> "<gray>✓ Завершён — награда получена";
      case EXPIRED -> "<dark_gray>✗ Истёк";
    };
  }

  private Component plain(String mm) {
    return MM.deserialize("<!italic>" + mm);
  }

  private String progressBar(double f, int len) {
    int filled = (int) Math.round(f * len);
    int empty = len - filled;
    // Цвет полосы по прогрессу
    String barColor = f >= 1.0 ? "<green>" : f >= 0.5 ? "<yellow>" : "<red>";
    return barColor + "█".repeat(filled) + "<dark_gray>" + "░".repeat(empty);
  }

  private String countdown(boolean weekly) {
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime t =
        weekly
            ? LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay()
            : LocalDate.now().plusDays(1).atStartOfDay();
    long s = Duration.between(now, t).getSeconds();
    return "%02d:%02d:%02d".formatted(s / 3600, (s % 3600) / 60, s % 60);
  }

  private String toTitleCase(String s) {
    if (s == null || s.isEmpty()) return s;
    String lower = s.toLowerCase(Locale.ROOT).replace('_', ' ');
    return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
  }
}
