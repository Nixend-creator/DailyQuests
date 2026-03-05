package dev.n1xend.dailyquests.quest;

import java.util.List;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Иммутабельное описание награды за квест или streak milestone.
 *
 * <p>Нулевые значения означают "не выдавать": exp=0 → не давать опыт, money=0 → не давать деньги,
 * items пустой → не давать предметы.
 */
public record Reward(int exp, double money, List<RewardItem> items, List<String> commands) {

  public Reward {
    Objects.requireNonNull(items, "items");
    Objects.requireNonNull(commands, "commands");
    items = List.copyOf(items); // иммутабельность
    commands = List.copyOf(commands);
  }

  public static final Reward EMPTY = new Reward(0, 0.0, List.of(), List.of());

  public boolean hasExp() {
    return exp > 0;
  }

  public boolean hasMoney() {
    return money > 0;
  }

  public boolean hasItems() {
    return !items.isEmpty();
  }

  public boolean hasCommands() {
    return !commands.isEmpty();
  }

  /** Загрузить из секции YAML (quests.yml → rewards). */
  @SuppressWarnings("unchecked")
  public static Reward load(ConfigurationSection section) {
    if (section == null) return EMPTY;

    int exp = section.getInt("exp", 0);
    double money = section.getDouble("money", 0.0);
    List<String> cmds = section.getStringList("commands");

    List<RewardItem> items =
        section.getMapList("items").stream()
            .map(
                m -> {
                  String mat = (String) m.get("material");
                  int amt = m.containsKey("amount") ? (int) m.get("amount") : 1;
                  return new RewardItem(Material.valueOf(mat), amt);
                })
            .toList();

    return new Reward(exp, money, items, cmds);
  }

  /** Одна позиция предмета в награде. */
  public record RewardItem(Material material, int amount) {
    public RewardItem {
      Objects.requireNonNull(material, "material");
      if (amount < 1) throw new IllegalArgumentException("amount must be >= 1");
    }
  }
}
