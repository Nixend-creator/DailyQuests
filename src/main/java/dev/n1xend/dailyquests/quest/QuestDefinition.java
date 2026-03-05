package dev.n1xend.dailyquests.quest;

import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Иммутабельный шаблон квеста, загруженный из quests.yml.
 *
 * <p>Это определение — не состояние. Состояние игрока хранится в {@link ActiveQuest}.
 *
 * <p>Пример в quests.yml:
 *
 * <pre>
 * id: kill_zombie_50
 * type: KILL
 * target: ZOMBIE
 * amount: 50
 * difficulty: EASY
 * rewards:
 *   exp: 300
 *   money: 50.0
 * </pre>
 */
public record QuestDefinition(
    String id,
    QuestType type,
    QuestPeriod period,
    String targetRaw, // строка из конфига: "ZOMBIE", "IRON_ORE", "ANY"
    int amount,
    QuestDifficulty difficulty,
    Reward reward) {

  public QuestDefinition {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(period, "period");
    Objects.requireNonNull(targetRaw, "targetRaw");
    Objects.requireNonNull(difficulty, "difficulty");
    Objects.requireNonNull(reward, "reward");
    if (id.isBlank()) throw new IllegalArgumentException("id must not be blank");
    if (amount < 1) throw new IllegalArgumentException("amount must be >= 1");
  }

  /**
   * Загрузить из секции quests.yml.
   *
   * @param section секция конкретного квеста
   * @param period DAILY или WEEKLY (определяется родительским списком)
   */
  public static QuestDefinition load(ConfigurationSection section, QuestPeriod period) {
    Objects.requireNonNull(section, "section");

    String id = Objects.requireNonNull(section.getString("id"), "quest id missing");
    QuestType type =
        QuestType.valueOf(
            Objects.requireNonNullElse(section.getString("type"), "KILL")
                .toUpperCase(java.util.Locale.ROOT));
    String targetRaw =
        Objects.requireNonNullElse(section.getString("target"), "ANY")
            .toUpperCase(java.util.Locale.ROOT);
    int amount = section.getInt("amount", 1);
    QuestDifficulty diff =
        QuestDifficulty.valueOf(
            Objects.requireNonNullElse(section.getString("difficulty"), "EASY")
                .toUpperCase(java.util.Locale.ROOT));
    Reward reward = Reward.load(section.getConfigurationSection("rewards"));

    return new QuestDefinition(id, type, period, targetRaw, amount, diff, reward);
  }

  /**
   * Для KILL: EntityType name. Для MINE/PLACE/CRAFT: Material name. Для WALK: игнорируется. "ANY" =
   * любой тип.
   */
  /**
   * Проверяет совпадение цели с добытым/убитым материалом.
   *
   * <p>Поддерживает «группы руд»: квест на GOLD_ORE засчитывает и DEEPSLATE_GOLD_ORE, и
   * NETHER_GOLD_ORE — потому что геймплейно это «добыча золота» в любом измерении. Аналогично для
   * COAL, IRON, COPPER, LAPIS, REDSTONE, DIAMOND, EMERALD, QUARTZ.
   */
  public boolean matchesTarget(String entityOrMaterial) {
    if (targetRaw.equals("ANY")) return true;
    if (targetRaw.equalsIgnoreCase(entityOrMaterial)) return true;
    // Группы руд: GOLD_ORE матчит DEEPSLATE_GOLD_ORE и NETHER_GOLD_ORE
    return oreGroupMatches(
        targetRaw.toUpperCase(java.util.Locale.ROOT),
        entityOrMaterial.toUpperCase(java.util.Locale.ROOT));
  }

  private static boolean oreGroupMatches(String target, String actual) {
    // Убрать префиксы DEEPSLATE_ и NETHER_ для сравнения базовой руды
    String baseActual = actual.replace("DEEPSLATE_", "").replace("NETHER_", "");
    String baseTarget = target.replace("DEEPSLATE_", "").replace("NETHER_", "");
    // Если базовые имена совпадают — это та же руда
    if (baseTarget.equals(baseActual)) return true;
    // Спец. случай: NETHER_QUARTZ_ORE → базовое QUARTZ_ORE,
    // квест может быть на NETHER_QUARTZ_ORE или просто QUARTZ_ORE
    if (target.contains("QUARTZ") && actual.contains("QUARTZ")) return true;
    return false;
  }

  /**
   * Для MINE/PLACE/CRAFT — можно получить Material напрямую. Возвращает null если targetRaw = "ANY"
   * или тип — KILL/WALK.
   */
  public Material targetMaterial() {
    if (targetRaw.equals("ANY")) return null;
    try {
      return Material.valueOf(targetRaw);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  /** Удобный дисплей для GUI/логов. */
  public String displayName() {
    return "[%s] %s %d×%s".formatted(period.lowerName(), type.name(), amount, targetRaw);
  }
}
